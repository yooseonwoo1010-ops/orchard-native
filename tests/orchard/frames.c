// SPDX-License-Identifier: GPL-3.0-or-later
// Self-contained AArch64 guest. A moving synthetic gradient and a sliding grid.
// The only OS services used are Darwin write and exit. No SDK or Apple binaries.
typedef unsigned int u32;
typedef unsigned long usize;
static long output(int fd, const void *address, usize size) {
    register long a0 asm("x0") = fd;
    register const void *a1 asm("x1") = address;
    register usize a2 asm("x2") = size;
    register long call asm("x16") = 4;
    asm volatile("svc #0x80\n\tcneg %0, %0, cs"
        : "+r"(a0) : "r"(a1), "r"(a2), "r"(call) : "memory","cc");
    return a0;
}
__attribute__((noreturn)) static void finish(int code) {
    register long arg asm("x0") = code;
    register long call asm("x16") = 1;
    asm volatile("svc #0x80" :: "r"(arg), "r"(call) : "memory","cc");
    __builtin_unreachable();
}
__attribute__((section(".start"),noreturn)) void draw(void) {
    u32 *const pixels = (u32*)0x100010000UL;  // this guest's own writable segment
    for (unsigned n=0; n<FRAMES; n++) {
        for (unsigned y=0; y<HEIGHT; y++) {
            unsigned green = ((y + n*5) & 255) << 8;
            for (unsigned x=0; x<WIDTH; x++) {
                unsigned scroll = x + n*11;
                unsigned cell = ((scroll&127)<94 && (y&127)<89);
                pixels[y*WIDTH+x] = 0xff000000u | ((scroll&255)<<16) | green |
                    ((cell ? 210 : 20) + (n&15));
            }
        }
        pixels[0]=n;
        usize sent=0;
        const usize size=WIDTH*HEIGHT*4u;
        while (sent<size) {
            long k=output(1, (const char*)pixels+sent, size-sent);
            if(k<=0 || (usize)k>size-sent) finish(22);
            sent+=k;
        }
    }
    finish(0);
}
