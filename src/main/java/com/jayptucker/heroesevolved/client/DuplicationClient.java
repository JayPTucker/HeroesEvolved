package com.jayptucker.heroesevolved.client;
public final class DuplicationClient {
    private static int others;
    public static void selves(com.jayptucker.heroesevolved.network.SelvesPayload p) { others = p.others().size(); }
    public static void view(com.jayptucker.heroesevolved.network.SelvesViewPayload p) {}
    public static int count() { return 1 + others; }
}
