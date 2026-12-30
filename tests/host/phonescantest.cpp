// SPDX-License-Identifier: GPL-3.0-or-later
#include "../../kernel/hostlink.h"
#include "../../kernel/panel_reader.h"
#include <cassert>
#include <cstdio>
#include <array>
using namespace idroid::hostlink;
static_assert(record_size(magic_of("IDHZ"))==20 && magic_of("IDHZ")==0x5a484449);
int main() {
  ScanBudget budget{};
  for (int rate : std::array<int,8>{30,48,60,90,120,144,165,240}) {
    for (unsigned hint : std::array<unsigned,6>{0,30,90,120,121,0xffffffffu}) {
      for (bool active : {true,false}) {
        const int fps=budget.choose(100,rate,hint,active);
        assert(fps <= rate && fps <= 120);
        if (!active || (hint!=90 && hint!=120)) assert(fps<=60);
        ScanPacer pacer{};
        int count=0;
        for(uint64_t t=1000000;t<2000000;t+=100) {
          if (pacer.wait_us(t,fps)) continue;
          pacer.note_scan(t,fps); ++count;
        }
        assert(count>=fps-1 && count<=fps+1);
        if (rate==120 && active) printf("Synthetic scan opportunities in 1s, requested %u: %d\n",hint,count);
      }
    }
  }
  assert(budget.choose(42,120,120,true)==120);
  for (int i=0;i<4;i++) budget.cost(30000*i,30000*i+9500,120);
  assert(budget.choose(100000,120,120,true)==60);
  assert(budget.choose(3099499,120,120,true)==60);
  assert(budget.choose(3099500,120,120,true)==120);
  assert(budget.choose(3100000,60,120,true)==60);
  assert(budget.choose(4100000,120,120,false)==60);
  assert(budget.choose(4200000,120,90,true)==90);
  puts("OK: rate limits, thermal/saver withdrawal, recovery and overruns");
}
