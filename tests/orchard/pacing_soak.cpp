// SPDX-License-Identifier: GPL-3.0-or-later
// Deterministic desktop stress fixture, NOT a real display or an Android FPS measurement.
// Each pass drives the production timing code at synthetic panel rates. The --until
// mode also samples the test process once a second; suspended time is never replayed.
#include "../../kernel/frame_pace.h"
#include "../../kernel/frame_phase.h"
#include "../../kernel/display_link.h"
#include <array>
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <cstdint>
#include <thread>
#include <string>
using namespace std::chrono;
struct Stream {
  idroid::FramePace pace;
  idroid::FramePhase phase;
  DisplayRefreshState state{};
  uint64_t now=9000000000ull, events=0, stale=0, loss=0, held=0;
  uint32_t seq=0xffffff00u;
  void run(int hz, int mode, int sec, uint32_t& x) {
    int64_t period=1000000000LL/hz;
    bool tight=mode&1;
    if (sec%53==52) now+=5'000'000'000ull;
    for (int i=0;i<hz;i++) {
      x^=x<<13; x^=x>>17; x^=x<<5;
      bool limited=mode==5 && sec%9<3;
      float panel=(mode>=4 ? 120 : hz);
      int changed=0;
      float actual=display_update_refresh_state(&state, mode==7?(sec/7)%2:0,panel,
            limited?60.f:float(hz),limited,1,&changed);
      if (!(actual>0 && actual<=panel && (!limited || actual<=60))) std::abort();
      if (mode==6 && !(x%19)) now+=6*period;
      now+=period;
      uint64_t latchLead=period*3/5;
      uint64_t asked=now+period+latchLead;
      uint64_t target=pace.not_before(++seq,asked,now,latchLead,period,tight);
      unsigned heldFrames=pace.later();
      if (heldFrames>idroid::FramePace::most(period) || (tight && heldFrames>1)
          || target+period/4!=asked+heldFrames*period) std::abort();
      held+=heldFrames;
      bool burst=mode>=2 && ((sec%7<2 && (x%3==0)) || (x%37==0));
      uint64_t glass=target+period/4+(burst?period:0);
      int64_t slack=burst?-period/3:period/4;
      bool missing=(mode>2 && x%11==1);
      uint64_t sent=now+period/3;
      uint64_t transit=period/7+(x%10000);
      if (missing) ++loss;
      pace.returned(seq,sent+transit);
      if (mode==7 && !(x%17)) {
        pace.shown(seq-39,glass-period,0,0);
        ++stale;
      }
      pace.shown(seq,missing?0:glass,glass-sent,transit,!missing,slack);
      phase.observe(glass,period,latchLead,slack,!missing);
      if (!phase.lead(latchLead) || phase.lead(latchLead)>uint64_t(period)) std::abort();
      ++events;
    }
  }
};
int main(int argc, char** argv) {
  if(argc<3) return 2;
  bool paced=std::string(argv[1])=="--until";
  int64_t end=atoll(argv[2]);
  uint32_t seed=argc>3?strtoul(argv[3],nullptr,10):81223;
  std::array<Stream,8> streams{};
  auto epoch=[](){return duration_cast<seconds>(system_clock::now().time_since_epoch()).count();};
  auto start=epoch();
  for(int i=0; paced?epoch()<end:i<end;i++) {
    auto next=steady_clock::now()+seconds(1);
    int profile[]={60,60,90,120,120,i%9<3?60:120,(i%2)?90:120,(i/7%2)?60:120};
    uint64_t total=0,missing=0,late=0,held=0;
    for(int j=0;j<8;j++){
      streams[j].run(profile[j],j,i,seed);
      total+=streams[j].events; missing+=streams[j].loss; late+=streams[j].stale; held+=streams[j].held;
    }
    if ((i%15==0 && paced) || (!paced && i+1==end) || (paced && epoch()+1>=end)) {
      printf("start=%lld utc=%lld blocks=%d cases=%llu missing=%llu stale=%llu held=%llu seed=%u\n",
             (long long)start,(long long)epoch(),i+1,(unsigned long long)total,
             (unsigned long long)missing,(unsigned long long)late,(unsigned long long)held,seed);
      fflush(stdout);
    }
    if (paced) std::this_thread::sleep_until(next);
  }
}
