// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.Objects;

/**
 * A channel of an actuator, i.e. one lamp, socket or blind, in the state the server knew when it was read. An actuator
 * may have several channels.
 */
public class Channel {
    private final @NotNull String id;
    private final @NotNull String name;
    private final @Nullable String room;
    private final @Nullable String floor;
    private final @NotNull Kind kind;
    private final @Nullable Boolean on;
    private final @Nullable Integer brightness;
    private final @Nullable Integer position;
    private final @Nullable Integer slats;
    private final @NotNull Functions functions;

    /**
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
    public Channel(final @NotNull String id,
                   final @NotNull String name,
                   final @Nullable String room,
                   final @Nullable String floor,
                   final @NotNull Kind kind,
                   final @Nullable Boolean on,
                   final @Nullable Integer brightness,
                   final @Nullable Integer position,
                   final @Nullable Integer slats,
                   final @NotNull Functions functions) {
        this.id = id;
        this.name = name;
        this.room = room;
        this.floor = floor;
        this.kind = kind;
        this.on = on;
        this.brightness = brightness;
        this.position = position;
        this.slats = slats;
        this.functions = functions;
    }

    /**
     * @return the ID: that of the device, a dash and the number of the channel
     */
    public @NotNull String getId() {
        return id;
    }

    /**
     * @return the name, which eNet calls the effect area
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * @return the room of the device, or null
     */
    public @Nullable String getRoom() {
        return room;
    }

    /**
     * @return the floor of the device, or null
     */
    public @Nullable String getFloor() {
        return floor;
    }

    /**
     * @return what the channel controls
     */
    public @NotNull Kind getKind() {
        return kind;
    }

    /**
     * @return whether it is on; null for blinds, and for actuators that do not report it
     */
    public @Nullable Boolean getOn() {
        return on;
    }

    /**
     * @return the brightness in percent; null for everything but dimmers, and for dimmers that do not report it
     */
    public @Nullable Integer getBrightness() {
        return brightness;
    }

    /**
     * @return how far a blind is closed, from 0 (open) to 100 (closed); null for everything else
     */
    public @Nullable Integer getPosition() {
        return position;
    }

    /**
     * @return how far the slats of a blind are closed, from 0 (open) to 100 (closed); null if it has none
     */
    public @Nullable Integer getSlats() {
        return slats;
    }

    /**
     * @return what can be called on the channel
     */
    public @NotNull Functions getFunctions() {
        return functions;
    }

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
     */
    public static class Functions {
        private final @Nullable String onOff;
        private final @Nullable String brightness;
        private final @Nullable String upDown;
        private final @Nullable String stop;
        private final @Nullable String position;
        private final @Nullable String slats;

        /**
         * @param onOff switches on and off
         * @param brightness sets the brightness
         * @param upDown moves a blind all the way
         * @param stop stops a moving blind
         * @param position moves a blind to a position
         * @param slats turns the slats
         */
        public Functions(final @Nullable String onOff,
                         final @Nullable String brightness,
                         final @Nullable String upDown,
                         final @Nullable String stop,
                         final @Nullable String position,
                         final @Nullable String slats) {
            this.onOff = onOff;
            this.brightness = brightness;
            this.upDown = upDown;
            this.stop = stop;
            this.position = position;
            this.slats = slats;
        }

        /**
         * @return switches on and off
         */
        public @Nullable String getOnOff() {
            return onOff;
        }

        /**
         * @return sets the brightness
         */
        public @Nullable String getBrightness() {
            return brightness;
        }

        /**
         * @return moves a blind all the way
         */
        public @Nullable String getUpDown() {
            return upDown;
        }

        /**
         * @return stops a moving blind
         */
        public @Nullable String getStop() {
            return stop;
        }

        /**
         * @return moves a blind to a position
         */
        public @Nullable String getPosition() {
            return position;
        }

        /**
         * @return turns the slats
         */
        public @Nullable String getSlats() {
            return slats;
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Functions that)) {
                return false;
            }
            return Objects.equals(onOff, that.onOff)
                    && Objects.equals(brightness, that.brightness)
                    && Objects.equals(upDown, that.upDown)
                    && Objects.equals(stop, that.stop)
                    && Objects.equals(position, that.position)
                    && Objects.equals(slats, that.slats);
        }

        @Override
        public int hashCode() {
            return Objects.hash(onOff, brightness, upDown, stop, position, slats);
        }

        @Override
        public String toString() {
            return "Functions[onOff=" + onOff + ", brightness=" + brightness + ", upDown=" + upDown + ", stop=" + stop + ", position=" + position + ", slats=" + slats + "]";
        }
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Channel that)) {
            return false;
        }
        return Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(room, that.room)
                && Objects.equals(floor, that.floor)
                && Objects.equals(kind, that.kind)
                && Objects.equals(on, that.on)
                && Objects.equals(brightness, that.brightness)
                && Objects.equals(position, that.position)
                && Objects.equals(slats, that.slats)
                && Objects.equals(functions, that.functions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, room, floor, kind, on, brightness, position, slats, functions);
    }

    @Override
    public String toString() {
        return "Channel[id=" + id + ", name=" + name + ", room=" + room + ", floor=" + floor + ", kind=" + kind + ", on=" + on + ", brightness=" + brightness + ", position=" + position + ", slats=" + slats + ", functions=" + functions + "]";
    }
}
