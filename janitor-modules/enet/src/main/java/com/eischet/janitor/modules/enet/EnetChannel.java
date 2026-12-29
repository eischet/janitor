// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.modules.enet.client.Channel;
import com.eischet.janitor.modules.enet.client.EnetClient;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/** A lamp, socket or blind, as scripts see it. */
public class EnetChannel extends JanitorComposed<EnetChannel> {

    public static final DispatchTable<EnetChannel> DISPATCH = new DispatchTable<>(EnetChannel.class);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "A channel of an eNet actuator, i.e. a lamp, socket or blind. The properties show the state when it was read; controlling it does not change them. A command returns when the server has accepted it, the server reports the new state a moment later.");
        DISPATCH.addStringProperty("id", EnetChannel::getId)
                .setMetaData(Janitor.MetaData.HELP, "id: The ID, which stays the same when the channel is renamed; read-only.");
        DISPATCH.addStringProperty("name", EnetChannel::getName)
                .setMetaData(Janitor.MetaData.HELP, "name: The name; read-only.");
        DISPATCH.addStringProperty("room", self -> self.channel.getRoom())
                .setMetaData(Janitor.MetaData.HELP, "room: The name of the room, or null; read-only.");
        DISPATCH.addStringProperty("floor", self -> self.channel.getFloor())
                .setMetaData(Janitor.MetaData.HELP, "floor: The name of the floor, or null; read-only.");
        DISPATCH.addStringProperty("kind", self -> self.channel.getKind().name().toLowerCase(Locale.ROOT))
                .setMetaData(Janitor.MetaData.HELP, "kind: \"switch\", \"dimmer\" or \"blind\"; read-only.");
        DISPATCH.addObjectProperty("on", self -> Janitor.nullableBooleanOf(self.channel.getOn()))
                .setMetaData(Janitor.MetaData.HELP, "on: Whether the channel was on; null for blinds, and for actuators that do not report it; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.BOOL);
        DISPATCH.addNullableIntegerProperty("brightness", self -> self.channel.getBrightness())
                .setMetaData(Janitor.MetaData.HELP, "brightness: The brightness of a dimmer in percent; null for everything else, and for dimmers that do not report it; read-only.");
        DISPATCH.addNullableIntegerProperty("position", self -> self.channel.getPosition())
                .setMetaData(Janitor.MetaData.HELP, "position: How far a blind was closed, from 0 (open) to 100 (closed); null for everything else; read-only.");
        DISPATCH.addNullableIntegerProperty("slats", self -> self.channel.getSlats())
                .setMetaData(Janitor.MetaData.HELP, "slats: How far the slats of a blind were closed, from 0 (open) to 100 (closed); null if it has none; read-only.");
        DISPATCH.addVoidMethod("turnOn", (self, process, args) -> {
            args.require(0);
            EnetModule.command(process, () -> self.client.setOn(self.channel, true));
        }).setMetaData(Janitor.MetaData.HELP, "turnOn(): Turns a switch or dimmer on; an error for blinds.");
        DISPATCH.addVoidMethod("turnOff", (self, process, args) -> {
            args.require(0);
            EnetModule.command(process, () -> self.client.setOn(self.channel, false));
        }).setMetaData(Janitor.MetaData.HELP, "turnOff(): Turns a switch or dimmer off; an error for blinds.");
        DISPATCH.addVoidMethod("dim", (self, process, args) -> {
            args.require(1);
            final int percent = (int) Math.round(args.getRequiredJNumber(0).toDouble());
            EnetModule.command(process, () -> self.client.setBrightness(self.channel, percent));
        }).setMetaData(Janitor.MetaData.HELP, "dim(percent): Sets the brightness of a dimmer from 0 to 100 percent, which also turns it on; 0 turns it off; an error for everything else.");
        DISPATCH.addVoidMethod("up", (self, process, args) -> {
            args.require(0);
            EnetModule.command(process, () -> self.client.move(self.channel, false));
        }).setMetaData(Janitor.MetaData.HELP, "up(): Opens a blind; an error for everything else.");
        DISPATCH.addVoidMethod("down", (self, process, args) -> {
            args.require(0);
            EnetModule.command(process, () -> self.client.move(self.channel, true));
        }).setMetaData(Janitor.MetaData.HELP, "down(): Closes a blind; an error for everything else.");
        DISPATCH.addVoidMethod("stop", (self, process, args) -> {
            args.require(0);
            EnetModule.command(process, () -> self.client.stop(self.channel));
        }).setMetaData(Janitor.MetaData.HELP, "stop(): Stops a moving blind; an error for everything else.");
        DISPATCH.addVoidMethod("moveTo", (self, process, args) -> {
            args.require(1);
            final int percent = (int) Math.round(args.getRequiredJNumber(0).toDouble());
            EnetModule.command(process, () -> self.client.setPosition(self.channel, percent));
        }).setMetaData(Janitor.MetaData.HELP, "moveTo(percent): Moves a blind to a position from 0 (open) to 100 (closed); an error for everything else.");
        DISPATCH.addVoidMethod("turnSlats", (self, process, args) -> {
            args.require(1);
            final int percent = (int) Math.round(args.getRequiredJNumber(0).toDouble());
            EnetModule.command(process, () -> self.client.setSlats(self.channel, percent));
        }).setMetaData(Janitor.MetaData.HELP, "turnSlats(percent): Turns the slats of a blind, from 0 (open) to 100 (closed); an error if it has none.");
    }

    private final @NotNull EnetClient client;
    private final @NotNull Channel channel;

    EnetChannel(final @NotNull EnetClient client, final @NotNull Channel channel) {
        super(DISPATCH);
        this.client = client;
        this.channel = channel;
    }

    public @NotNull String getId() {
        return channel.getId();
    }

    public @NotNull String getName() {
        return channel.getName();
    }

    @Override
    public String toString() {
        return channel.toString();
    }
}
