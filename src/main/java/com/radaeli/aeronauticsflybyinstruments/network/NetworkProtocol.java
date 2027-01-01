package com.radaeli.aeronauticsflybyinstruments.network;

/**
 * The one protocol version of every payload of the mod. Client and server must run builds with the same value;
 * NeoForge refuses the connection with a clear message otherwise. Raise it whenever any payload changes its fields,
 * its codec or its meaning, so a player with an older client is told to update instead of desyncing.
 */
public final class NetworkProtocol {
    /**
     * 6: first unified version (0.5.0); every registrar used its own number before (1 to 5).
     * 7: callout play/stop and the Aural Warning Module screen; the Minimums dial action (0.6.0).
     * 8: the Navigation Display feed, screen and actions; the ND Range dial action and ND Mode button action
     * (0.6.0-beta.2).
     * 9: the Altimeter Module and Vertical Speed Indicator feed, screen and actions; the Selected Altitude dial
     * action; the Attitude Indicator altitude tape source (0.6.0-beta.3).
     * 10: the Turn Coordinator feed, screen and actions (0.6.0-beta.4).
     * 11: the terrain map (TAWS) of the Navigation Display: its state in the feed and the screen, the terrain action
     * and the ND Terrain button action (0.6.0-beta.5).
     * 12: the EICAS screens: readings, layout, editor, edit result and action payloads (0.6.0-beta.6).
     * 13: low altitude mode on the Avionics Computer screen and the Toggle Switch (0.6.0-beta.6).
     * 14: I/O Port and I/O Manager screens (0.6.0-beta.7).
     * 15: the AGL reference of the Altimeter Module; up to eight wires per connector and support (0.6.0-beta.8).
     * 16: the flows of the I/O Manager; who commands a port, its direct commands and its Redstone Link (0.6.0-beta.9).
     */
    public static final String VERSION = "16";

    private NetworkProtocol() {}
}
