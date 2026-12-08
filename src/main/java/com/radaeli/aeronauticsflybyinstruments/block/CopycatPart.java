package com.radaeli.aeronauticsflybyinstruments.block;

/** The two materials of a Copycat Modular Table: the rim around it and the top inside it. */
public enum CopycatPart {
    RIM, TOP;

    public CopycatPart other() {
        return this == RIM ? TOP : RIM;
    }
}
