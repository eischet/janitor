// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A channel of an actuator, i.e. one lamp, socket or blind, in the state the server knew when it was read. An actuator
 * may have several channels.
 * @param id the ID: that of the device, a dash and the number of the channel
 * @param name the name, which eNet calls the effect area
 * @param room the room of the device, or null
 * @param floor the floor of the device, or null
 * @param kind what the channel controls
 * @param on whether it is on; null for blinds, and for actuators that do not report it
 * @param brightness the brightness in percent; null for everything but dimmers, and for dimmers that do not report it
 * @param position how far a blind is closed, from 0 (open) to 100 (closed); null for everything else
 * @param slats how far the slats of a blind are closed, from 0 (open) to 100 (closed); null if it has none
 * @param functions what can be called on the channel
 */
public record Channel(@NotNull String id, @NotNull String name, @Nullable String room, @Nullable String floor, @NotNull Kind kind,
                      @Nullable Boolean on, @Nullable Integer brightness, @Nullable Integer position, @Nullable Integer slats,
                      @NotNull Functions functions) {

    /** What a channel controls. */
    public enum Kind {
        /** Something that is on or off, e.g. a lamp or a socket. */
        SWITCH,
        /** A lamp that can be dimmed. */
        DIMMER,
        /** A blind or a shutter. */
        BLIND
    }

    /**
     * The IDs of the functions through which the server controls the channel, each null if the channel does not have it.
     * @param onOff switches on and off
     * @param brightness sets the brightness
     * @param upDown moves a blind all the way
     * @param stop stops a moving blind
     * @param position moves a blind to a position
     * @param slats turns the slats
     */
    public record Functions(@Nullable String onOff, @Nullable String brightness, @Nullable String upDown, @Nullable String stop,
                            @Nullable String position, @Nullable String slats) {
    }
}
