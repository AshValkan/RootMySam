"""Repack arm64 shared libraries so every PT_LOAD satisfies
vaddr == offset (mod 16384) and p_align = 0x10000 (16 KB page support).

This mirrors what a relink with -Wl,-z,max-page-size=16384 produces:
file padding is inserted between LOAD segments, vaddrs are untouched,
so relocation/Dynamic/Symbol tables stay valid.

Only ET_DYN (shared object / PIE) inputs are accepted. The result is
verified before the original file is replaced.
"""
import os
import shutil
import struct
import sys

PAGE = 0x10000


def parse(data):
    assert data[:4] == b'\x7fELF', 'not an ELF'
    ei_class, ei_data = data[4], data[5]
    assert ei_class == 2 and ei_data == 1, 'only ELF64 little-endian'
    (e_type, e_machine, e_version, e_entry, e_phoff, e_shoff, e_flags,
     e_ehsize, e_phentsize, e_phnum, e_shentsize, e_shnum,
     e_shstrndx) = struct.unpack_from('<HHIQQQIHHHHHH', data, 16)
    assert e_type == 3, f'only ET_DYN supported (got {e_type})'
    phdrs = []
    for i in range(e_phnum):
        off = e_phoff + i * e_phentsize
        (p_type, p_flags, p_offset, p_vaddr, p_paddr, p_filesz, p_memsz,
         p_align) = struct.unpack_from('<IIQQQQQQ', data, off)
        phdrs.append(dict(idx=i, type=p_type, flags=p_flags, offset=p_offset,
                          vaddr=p_vaddr, filesz=p_filesz, memsz=p_memsz,
                          align=p_align, hdr_off=off))
    shdrs = []
    for i in range(e_shnum):
        off = e_shoff + i * e_shentsize
        (sh_name, sh_type, sh_flags, sh_addr, sh_offset, sh_size,
         sh_link, sh_info, sh_addralign, sh_entsize) = struct.unpack_from('<IIQQQQIIQQ', data, off)
        shdrs.append(dict(idx=i, name=sh_name, type=sh_type, flags=sh_flags,
                          addr=sh_addr, offset=sh_offset, size=sh_size,
                          link=sh_link, info=sh_info, addralign=sh_addralign,
                          entsize=sh_entsize, hdr_off=off))
    return dict(e_type=e_type, e_machine=e_machine, e_entry=e_entry,
                e_phoff=e_phoff, e_shoff=e_shoff, e_flags=e_flags,
                e_ehsize=e_ehsize, e_phentsize=e_phentsize, e_phnum=e_phnum,
                e_shentsize=e_shentsize, e_shnum=e_shnum, e_shstrndx=e_shstrndx,
                phdrs=phdrs, shdrs=shdrs)


def repack(data):
    elf = parse(data)
    loads = [p for p in elf['phdrs'] if p['type'] == 1]  # PT_LOAD
    loads.sort(key=lambda p: p['offset'])

    # ensure congruence first: vaddr == offset (mod PAGE) via per-segment padding
    plan = []          # (old_start, old_end, pad)
    cum = 0
    prev_orig_end = 0
    for p in loads:
        start, size = p['offset'], p['filesz']
        if start < prev_orig_end:
            raise SystemExit('overlapping PT_LOAD segments are not supported')
        pad = (p['vaddr'] - (start + cum)) % PAGE
        plan.append((start, start + size, pad))
        cum += pad
        prev_orig_end = start + size

    # verify final congruence happens after emit (see verify())
    # compute shift for every file position
    marks = sorted([(s, pad) for (s, _, pad) in plan])
    def shift_at(pos):
        sh = 0
        for s, pad in marks:
            if pos >= s:
                sh += pad
        return sh

    out = bytearray()
    cursor = 0  # output position
    # Walk original file in order: headers, gaps, segments, tail
    # 1) ELF header + program headers (before first segment)
    first_seg = loads[0]['offset']
    head_end = max(elf['e_phoff'] + elf['e_phnum'] * elf['e_phentsize'], first_seg)
    out += data[:first_seg]
    cursor = first_seg

    # 2) emit segments with padding, carrying any inter-segment gap data
    pieces = []  # (orig_start, orig_end) of raw chunks in order
    emit_order = sorted(loads, key=lambda p: p['offset'])
    covered = []
    for p in emit_order:
        s, size = p['offset'], p['filesz']
        covered.append((s, s + size))
    # build chunk list: segments plus the gaps between them
    chunks = []
    pos = first_seg
    for (s, e, pad) in plan:
        if s > pos:
            chunks.append((pos, s, 0))          # gap data, no extra pad
        chunks.append((s, e, pad))              # segment with leading pad
        pos = e
    tail_start = pos
    tail = data[tail_start:]

    new_offsets = {}
    for (s, e, pad) in chunks:
        out += b'\0' * pad
        out += data[s:e]
    # section headers and other tail data shift by total pad
    total_pad = sum(pad for (_, _, pad) in plan)
    out += tail

    # patch ELF header fields
    struct.pack_into('<Q', out, 0x28, elf['e_shoff'] + total_pad)   # e_shoff
    # patch program headers
    for p in elf['phdrs']:
        off = p['hdr_off']
        p_type = p['type']
        new_poff = p['offset'] + shift_for(p['offset'], plan)
        struct.pack_into('<Q', out, off + 8, new_poff)              # p_offset
        if p_type == 1:                                             # PT_LOAD
            struct.pack_into('<Q', out, off + 48, PAGE)             # p_align (Phdr64: type4 flags4 off8 vaddr8 paddr8 filesz8 memsz8 align8)
    # patch section headers — the table itself moved with the tail, so patch at the NEW location
    for i, sh in enumerate(elf['shdrs']):
        off = elf['e_shoff'] + total_pad + i * elf['e_shentsize']
        struct.pack_into('<Q', out, off + 24, sh['offset'] + shift_for(sh['offset'], plan))
    return bytes(out)


def shift_for(pos, plan):
    sh = 0
    for (s, e, pad) in plan:
        if pos >= s:
            sh += pad
    return sh


def verify(data):
    elf = parse(data)
    ok = True
    for p in elf['phdrs']:
        if p['type'] == 1:
            if p['align'] < PAGE:
                print('  FAIL align', hex(p['align'])); ok = False
            if (p['vaddr'] - p['offset']) % PAGE != 0:
                print('  FAIL congruence', hex(p['vaddr']), hex(p['offset'])); ok = False
            if p['offset'] + p['filesz'] > len(data):
                print('  FAIL range'); ok = False
    return ok


def main(paths):
    for path in paths:
        data = open(path, 'rb').read()
        elf = parse(data)
        loads = [p for p in elf['phdrs'] if p['type'] == 1]
        if all(p['align'] >= PAGE and (p['vaddr'] - p['offset']) % PAGE == 0 for p in loads):
            print(f'{os.path.basename(path)}: already 16K-aligned, skip')
            continue
        out = repack(bytearray(data))
        if not verify(out):
            print(f'{os.path.basename(path)}: verification FAILED, keeping original')
            continue
        # structural sanity: symbol/section count preserved
        elf2 = parse(out)
        assert elf2['e_shnum'] == elf['e_shnum'] and elf2['e_phnum'] == elf['e_phnum']
        shutil.copy2(path, path + '.4k.bak')
        open(path, 'wb').write(out)
        print(f'{os.path.basename(path)}: repacked {len(data)} -> {len(out)} bytes (backup .4k.bak)')


if __name__ == '__main__':
    main(sys.argv[1:])
