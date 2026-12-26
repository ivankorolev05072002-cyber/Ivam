package com.craftphone.client;

import com.craftphone.Net;

import java.util.*;

public class ClientState {
    public static Net.Sync data = new Net.Sync(List.of(), List.of(), Set.of(), Map.of(), false);

    public static void accept(Net.Sync sync) { data = sync; }

    public static String name(UUID id) { return data.names().getOrDefault(id, "???"); }
}
