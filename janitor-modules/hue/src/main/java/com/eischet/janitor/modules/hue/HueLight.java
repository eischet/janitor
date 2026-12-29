// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.modules.hue.client.HueClient;
import com.eischet.janitor.modules.hue.client.Light;
import org.jetbrains.annotations.NotNull;

/** A light, as scripts see it. */
public class HueLight extends JanitorComposed<HueLight> {

    public static final DispatchTable<HueLight> DISPATCH = new DispatchTable<>(HueLight.class);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "A light of a Hue bridge. The properties show the state when it was read; switching it does not change them.");
        DISPATCH.addStringProperty("id", HueLight::getId)
                .setMetaData(Janitor.MetaData.HELP, "id: The ID, which stays the same when the light is renamed; read-only.");
        DISPATCH.addStringProperty("name", HueLight::getName)
                .setMetaData(Janitor.MetaData.HELP, "name: The name; read-only.");
        DISPATCH.addBooleanProperty("on", self -> self.light.isOn())
                .setMetaData(Janitor.MetaData.HELP, "on: Whether the light was on; read-only.");
        DISPATCH.addObjectProperty("brightness", self -> Janitor.nullableFloatingPoint(self.light.getBrightness()))
                .setMetaData(Janitor.MetaData.HELP, "brightness: The brightness in percent, which a light also has while it is off; null if it cannot be dimmed; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.FLOAT);
        DISPATCH.addBooleanProperty("reachable", self -> self.light.isReachable())
                .setMetaData(Janitor.MetaData.HELP, "reachable: Whether the bridge could reach the light; false e.g. if a wall switch cut its power; read-only.");
        DISPATCH.addVoidMethod("turnOn", (self, process, args) -> {
            args.require(0);
            HueModule.call(process, () -> self.set(true, null));
        }).setMetaData(Janitor.MetaData.HELP, "turnOn(): Turns the light on, with the brightness it had before.");
        DISPATCH.addVoidMethod("turnOff", (self, process, args) -> {
            args.require(0);
            HueModule.call(process, () -> self.set(false, null));
        }).setMetaData(Janitor.MetaData.HELP, "turnOff(): Turns the light off.");
        DISPATCH.addVoidMethod("dim", (self, process, args) -> {
            args.require(1);
            final double percent = args.getRequiredJNumber(0).toDouble();
            HueModule.call(process, () -> percent == 0 ? self.set(false, null) : self.set(true, percent));
        }).setMetaData(Janitor.MetaData.HELP, "dim(percent): Turns the light on with a brightness from 0 to 100 percent; 0 turns it off.");
    }

    private final @NotNull HueClient client;
    private final @NotNull Light light;

    HueLight(final @NotNull HueClient client, final @NotNull Light light) {
        super(DISPATCH);
        this.client = client;
        this.light = light;
    }

    private Void set(final boolean on, final Double brightness) {
        client.setLight(light, on, brightness);
        return null;
    }

    public @NotNull String getId() {
        return light.getId();
    }

    public @NotNull String getName() {
        return light.getName();
    }

    @Override
    public String toString() {
        return light.toString();
    }
}
