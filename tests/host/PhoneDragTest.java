// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/** Tests exact hostlink wire bytes with a responsive writer, pressure and reconnection. */
public final class PhoneDragTest {
    static final int TOUCH=0x43544449, TIME=0x4D544449;
    private static void check(boolean ok) { if(!ok) throw new AssertionError(); }
    private static void point(PanelOutput out, long stamp, int id, int phase, float x) {
        out.sample(stamp, TOUCH).putInt(id).putInt(phase).putFloat(x).putFloat(.5f);
    }
    private static void drag(PanelOutput out, long stamp, int id, float x) {
        out.drag(stamp, TOUCH, id, 1, x, .5f);
    }
    private static byte[] bytes(PanelOutput out) throws IOException {
        ByteArrayOutputStream wire=new ByteArrayOutputStream();
        while(out.size()>0) {
            PanelOutput.Batch batch=out.removeFirst();
            batch.writeTo(wire);
            out.recycle(batch);
        }
        return wire.toByteArray();
    }
    private static void checkPoint(ByteBuffer b,int finger,int phase,float x) {
        check(b.getInt()==TOUCH && b.getInt()==finger && b.getInt()==phase
                && b.getFloat()==x && b.getFloat()==.5f);
    }
    private static void stamp(ByteBuffer b,long t) {
        check(b.getInt()==TIME && b.getLong()==t && b.getLong()==0);
    }
    public static void main(String[] args) throws Exception {
        PanelOutput fast=new PanelOutput(), before=new PanelOutput();
        for(int i=1;i<=2500;i++) {
            drag(fast,i,1,i); point(before,i,1,1,i);
            check(java.util.Arrays.equals(bytes(fast),bytes(before)));
        }
        long ms=1_000_000L;
        point(fast,ms,0,0,0);
        for(int i=1;i<=24;i++) drag(fast,(i+1)*ms,0,i);
        int n=fast.size();
        check(n==10);
        drag(fast,26*ms,0,23);  // reversal must retain the previous high point
        point(fast,27*ms,0,2,23);
        ByteBuffer b=ByteBuffer.wrap(bytes(fast)).order(ByteOrder.LITTLE_ENDIAN);
        stamp(b,ms); checkPoint(b,0,0,0);
        for(int i:new int[]{1,2,3,24}) {stamp(b,(i+1)*ms);checkPoint(b,0,1,i);}
        stamp(b,26*ms);checkPoint(b,0,1,23);
        stamp(b,27*ms);checkPoint(b,0,2,23);
        check(!b.hasRemaining());
        // Shared times, multiple fingers, non-motion records and reconnects are barriers.
        for(int i=1;i<=240;i++) {
            drag(fast,ms*i,0,i); point(fast,ms*i,1,1,i+1);
            point(before,ms*i,0,1,i); point(before,ms*i,1,1,i+1);
        }
        check(java.util.Arrays.equals(bytes(fast),bytes(before)));
        for(int i=1;i<=60;i++) drag(fast,i,1,i);
        fast.clear();
        drag(fast,1,2,1); b=ByteBuffer.wrap(bytes(fast)).order(ByteOrder.LITTLE_ENDIAN);
        stamp(b,1); checkPoint(b,2,1,1);
        Random r=new Random(120);
        long all=0, sent=0;
        for(int pass=0;pass<10000;pass++) {
            fast.clear();  // new stream: test time starts afresh
            long t=1;
            int moves=1+r.nextInt(160), id=pass%9;
            point(fast,t,id,0,0);
            for(int i=1;i<=moves;i++){ t+=ms*(1+r.nextInt(8)); drag(fast,t,id,i); }
            point(fast,t+1,id,pass%2==0?2:3,moves);
            b=ByteBuffer.wrap(bytes(fast)).order(ByteOrder.LITTLE_ENDIAN);
            stamp(b,1);checkPoint(b,id,0,0);
            int last=0;
            long prev=1;
            while(b.remaining()>40) {
                check(b.getInt()==TIME);long now=b.getLong();
                check(now>prev && now-prev<=33*ms && b.getLong()==0);
                int x=(int)b.getFloat(b.position()+12);check(x>last);
                checkPoint(b,id,1,x); last=x;prev=now;sent++;
            }
            check(last==moves && prev==t);
            stamp(b,t+1);checkPoint(b,id,pass%2==0?2:3,moves);
            check(!b.hasRemaining());all+=moves;
        }
        System.out.println("PhoneDrag: normal stream byte-identical; 10000 stalled gestures, moves "+all+" -> "+sent+"; all final positions and UP/CANCEL retained");
    }
}
