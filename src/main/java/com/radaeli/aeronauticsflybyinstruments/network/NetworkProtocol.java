package com.radaeli.aeronauticsflybyinstruments.network;

/**
 * The one protocol version of every payload of the mod. Client and server must run builds with the same value;
 * NeoForge refuses the connection with a clear message otherwise. Raise it whenever any payload changes its fields,
 * its codec or its meaning, so a player with an older client is told to update instead of desyncing.
 */
public final class NetworkProtocol {
    /** 6: first unified version (0.5.0); every registrar used its own number before (1 to 5). */
    public static final String VERSION = "6";

    private NetworkProtocol() {}
}
