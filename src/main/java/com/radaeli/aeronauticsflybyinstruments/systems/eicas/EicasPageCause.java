package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import java.util.Locale;

/** Why an EICAS screen changed page: what the {@code modular_table_eicas_page_changed} event reports. */
public enum EicasPageCause {
    /** A click on the screen's header (or a quick action of the editor). */
    PLAYER,
    /** A Pushbutton or Dial Knob. */
    INPUT,
    /** {@code setEicasPage} from a script. */
    LUA,
    /** A new systems alert. */
    AUTO;

    public String id() { return name().toLowerCase(Locale.ROOT); }
}
