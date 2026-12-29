// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.modules.hue.client.Group;
import com.eischet.janitor.modules.hue.client.Home;
import com.eischet.janitor.modules.hue.client.HueClient;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** A room or a zone, as scripts see it. */
public class HueGroup extends JanitorComposed<HueGroup> {

    public static final DispatchTable<HueGroup> DISPATCH = new DispatchTable<>(HueGroup.class);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "A room or zone of a Hue bridge. The properties show the state when it was read; switching it does not change them.");
        DISPATCH.addStringProperty("id", HueGroup::getId)
                .setMetaData(Janitor.MetaData.HELP, "id: The ID, which stays the same when the room or zone is renamed; read-only.");
        DISPATCH.addStringProperty("name", HueGroup::getName)
                .setMetaData(Janitor.MetaData.HELP, "name: The name; read-only.");
        DISPATCH.addBooleanProperty("zone", self -> self.group.isZone())
                .setMetaData(Janitor.MetaData.HELP, "zone: True for a zone, false for a room; read-only.");
        DISPATCH.addBooleanProperty("on", self -> self.group.isOn())
                .setMetaData(Janitor.MetaData.HELP, "on: Whether any light was on; read-only.");
        DISPATCH.addObjectProperty("brightness", self -> Janitor.nullableFloatingPoint(self.group.getBrightness()))
                .setMetaData(Janitor.MetaData.HELP, "brightness: The average brightness in percent, or null if unknown; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.FLOAT);
        DISPATCH.addObjectProperty("lights", self -> Janitor.list(self.lights()))
                .setMetaData(Janitor.MetaData.HELP, "lights: A list of the lights, read along with the room or zone; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.listOf(ScriptType.of(HueLight.DISPATCH)));
        DISPATCH.addObjectProperty("scenes", self -> Janitor.list(self.scenes()))
                .setMetaData(Janitor.MetaData.HELP, "scenes: A list of the scenes, read along with the room or zone; read-only.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.listOf(ScriptType.of(HueScene.DISPATCH)));
        DISPATCH.addMethod("scene", (self, process, args) -> {
            args.require(1);
            return HueBridge.find(process, args.getRequiredStringValue(0), self.scenes(), HueScene::getId, HueScene::getName);
        }).setMetaData(Janitor.MetaData.HELP, "scene(name): Returns the scene of this room or zone with that name, regardless of case, or that ID; null if there is none, an error if there are several with that name.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(HueScene.DISPATCH));
        DISPATCH.addVoidMethod("turnOn", (self, process, args) -> {
            args.require(0);
            HueModule.call(process, () -> self.set(true, null));
        }).setMetaData(Janitor.MetaData.HELP, "turnOn(): Turns all lights on, with the brightness they had before.");
        DISPATCH.addVoidMethod("turnOff", (self, process, args) -> {
            args.require(0);
            HueModule.call(process, () -> self.set(false, null));
        }).setMetaData(Janitor.MetaData.HELP, "turnOff(): Turns all lights off.");
        DISPATCH.addVoidMethod("dim", (self, process, args) -> {
            args.require(1);
            final double percent = args.getRequiredJNumber(0).toDouble();
            HueModule.call(process, () -> percent == 0 ? self.set(false, null) : self.set(true, percent));
        }).setMetaData(Janitor.MetaData.HELP, "dim(percent): Turns all lights on with a brightness from 0 to 100 percent; 0 turns them off.");
    }

    private final @NotNull HueClient client;
    private final @NotNull Home home;
    private final @NotNull Group group;

    HueGroup(final @NotNull HueClient client, final @NotNull Home home, final @NotNull Group group) {
        super(DISPATCH);
        this.client = client;
        this.home = home;
        this.group = group;
    }

    private Void set(final boolean on, final Double brightness) {
        client.setGroup(group, on, brightness);
        return null;
    }

    private List<HueLight> lights() {
        return home.getLights().stream().filter(light -> group.getLightIds().contains(light.getId())).map(light -> new HueLight(client, light)).toList();
    }

    private List<HueScene> scenes() {
        return home.getScenes().stream().filter(scene -> group.getId().equals(scene.getGroupId())).map(scene -> new HueScene(client, scene)).toList();
    }

    public @NotNull String getId() {
        return group.getId();
    }

    public @NotNull String getName() {
        return group.getName();
    }

    @Override
    public String toString() {
        return group.toString();
    }
}
