# SPDX-License-Identifier: GPL-3.0-or-later
"""Run the unmodified APK's arm64 ikernel on our freestanding Mach-O test pattern.
This is a headless software + pipe throughput measurement, NOT iOS UI or phone FPS.
"""
import json, os, pathlib, statistics, struct, subprocess, tempfile, time
from struct import pack
P = pathlib.Path
HERE = P(__file__).resolve().parent
ENGINE = P('ikernel').resolve()
PAGE, OFF, START = 16384, 4096, 0x100000000
WARM, N = 12, 180

def segment(name, addr, size, filelen, perm):
    return pack('<II16sQQQQIIII', 25, 72, name, addr, size, 0, filelen, perm, perm, 0, 0)

def macho(kind, code):
    assert len(code)+OFF<=PAGE
    base = START if kind==2 else 0
    cmd=[segment(b'__TEXT',base,PAGE,PAGE,5)]
    if kind==2:
        cmd.append(segment(b'__DATA', START+0x10000, 16<<20, 0, 3))
    state = [0]*34
    state[32] = base+OFF
    cmd.append(pack('<4I34Q', 5, 288, 6, 68, *state))
    header=pack('<8I',0xfeedfacf,0x0100000c,0,kind,len(cmd),sum(map(len,cmd)),0,0)
    return ((header+b''.join(cmd)).ljust(OFF,b'\0')+code).ljust(PAGE,b'\0')

def fixture(folder,w,h):
    root=folder/'root'
    lib=root/'usr/lib'
    lib.mkdir(parents=True)
    # Our loader has only one job: take the guest header passed on the stack and
    # start our entry at +4096. No dependencies, accounts, firmware, or downloads.
    (folder/'start.s').write_text('.text\nldr x9, [sp]\nadd x9, x9, #1, lsl #12\nbr x9\n')
    subprocess.run(['as','start.s','-o','start.o'],check=True,cwd=folder)
    subprocess.run(['objcopy','-O','binary','-j','.text','start.o','start.bin'],check=True,cwd=folder)
    (lib/'dyld').write_bytes(macho(7,(folder/'start.bin').read_bytes()))
    (lib/'dyld').chmod(0o755)
    # One read-only empty mapping for the fixture's shared-image catalog.
    cache=root/'System/Library/Caches/com.apple.dyld'
    cache.mkdir(parents=True)
    blob=bytearray(PAGE)
    struct.pack_into('<16sII',blob,0,b'dyld_v1  arm64e',0x240,1)
    struct.pack_into('<Q',blob,0xe8,PAGE)
    struct.pack_into('<QQQII',blob,0x240,0x180000000,PAGE,0,1,1)
    (cache/'dyld_shared_cache_arm64e').write_bytes(blob)
    subprocess.run(['gcc','-O3','-ffreestanding','-fno-stack-protector','-fno-asynchronous-unwind-tables',
                    '-fno-pie','-fno-pic',f'-DWIDTH={w}',f'-DHEIGHT={h}',f'-DFRAMES={N+WARM}',
                    '-c',HERE/'frames.c','-o','frame.o'],cwd=folder,check=True)
    (folder/'frame.ld').write_text('SECTIONS { . = 0x100001000; .text : { *(.start) *(.text*) *(.rodata*) } }')
    subprocess.run(['ld','-T','frame.ld','frame.o','-o','frame.elf'],cwd=folder,check=True)
    subprocess.run(['objcopy','-O','binary','-j','.text','frame.elf','frame.bin'],cwd=folder,check=True)
    (root/'frames').write_bytes(macho(2,(folder/'frame.bin').read_bytes()))
    (root/'frames').chmod(0o755)
    return root

def measure(w,h):
    with tempfile.TemporaryDirectory() as d:
        folder=P(d)
        root=fixture(folder,w,h)
        pipe=bytearray(w*h*4)
        times=[]
        with subprocess.Popen([ENGINE, '--root',root,'--refresh','120','--home-cores','--adaptive-phase','--short-queue','--panel',f'{w}x{h}',
                               '--log','load','/frames'],stdout=subprocess.PIPE) as proc:
            try:
                for i in range(WARM+N):
                    size=proc.stdout.readinto(pipe)
                    if size!=len(pipe):
                        raise RuntimeError(f'frame {i}: got {size} of {len(pipe)} bytes; exit={proc.poll()}')
                    if struct.unpack_from('<I',pipe,0)[0]!=i: raise ValueError('sequence mismatch')
                    for x,y in ((47,51),(w//2,h//2),(w-1,h-1)):
                        s=x+i*11
                        color=0xff000000|((s&255)<<16)|(((y+i*5)&255)<<8)|((210 if (s&127)<94 and (y&127)<89 else 20)+(i&15))
                        if struct.unpack_from('<I',pipe,4*(y*w+x))[0]!=color: raise ValueError('pixel mismatch')
                    times.append(time.monotonic_ns())
                if proc.wait(timeout=10)!=0: raise RuntimeError('guest did not exit cleanly')
            finally:
                if proc.poll() is None: proc.kill()
        ms=[(times[j]-times[j-1])/1e6 for j in range(WARM,WARM+N)]
        return dict(width=w,height=h,checked=N,seconds=sum(ms)/1000,fps=N*1000/sum(ms),
                    p50_ms=statistics.median(ms),p95_ms=sorted(ms)[int(0.95*N)-1],
                    under_8_33ms=sum(t<=1000/120 for t in ms))

if __name__=='__main__':
    assert os.uname().machine=='aarch64'
    data=[]
    for trial in range(3):
        for w,h in ([(692,1496),(780,1688)] if trial%2==0 else [(780,1688),(692,1496)]):
            result=measure(w,h)
            print('ORCHARD_CPU_PATTERN',trial+1,json.dumps(result), flush=True)
            data.append(result)
    P('cpu-pattern.json').write_text(json.dumps(data,indent=2))
