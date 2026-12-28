package com.altroz.nowplaying;
public class WayTest {
    static int ok, bad; static void is(String n, Object got, Object want) { if (got.equals(want)) ok++; else { bad++; System.out.println("WRONG " + n + ": " + got); } }
    public static void main(String[] a) {
        is("ours at first", Way.pick(Way.OWN, false, true), Way.OWN); is("the one used last", Way.pick(Way.MAPPLS, true, true), Way.MAPPLS); is("google too", Way.pick(Way.GOOGLE, true, true), Way.GOOGLE); is("ours without internet", Way.pick(Way.MAPPLS, true, false), Way.OWN); is("ours when it is gone", Way.pick(Way.MAPPLS, false, true), Way.OWN); is("organic never by itself", Way.pick(Way.ORGANIC, true, true), Way.OWN);
        is("mappls", Way.link(Way.MAPPLS, "Gateway, of India", 18.922, 72.8347), "mappls://navigation?places=18.922000,72.834700,Gateway%20of%20India&isNav=true&mode=driving");
        is("organic", Way.link(Way.ORGANIC, "A & B", 18.922, 72.8347), "geo:0,0?q=18.922000,72.834700(A%20B)");
        is("google", Way.link(Way.GOOGLE, "", 18.922, 72.8347), "google.navigation:q=18.922000,72.834700&mode=d"); is("no name", Way.link(Way.MAPPLS, " ,", 1, 2).contains(",Destination&"), true);
        System.out.println(ok + " right, " + bad + " wrong");
    }
}
