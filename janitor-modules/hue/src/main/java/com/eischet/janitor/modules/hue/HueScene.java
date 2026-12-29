// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.modules.hue.client.HueClient;
import com.eischet.janitor.modules.hue.client.Scene;
import org.jetbrains.annotations.NotNull;

/** A scene, as scripts see it. */
public class HueScene extends JanitorComposed<HueScene> {

    public static final DispatchTable<HueScene> DISPATCH = new DispatchTable<>(HueScene.class);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "A scene of a room or zone of a Hue bridge.");
        DISPATCH.addStringProperty("id", HueScene::getId)
                .setMetaData(Janitor.MetaData.HELP, "id: The ID, which stays the same when the scene is renamed; read-only.");
        DISPATCH.addStringProperty("name", HueScene::getName)
                .setMetaData(Janitor.MetaData.HELP, "name: The name, which is often the same in several rooms; read-only.");
        DISPATCH.addStringProperty("groupId", self -> self.scene.getGroupId())
                .setMetaData(Janitor.MetaData.HELP, "groupId: The ID of the scene's room or zone; read-only.");
        DISPATCH.addBooleanProperty("active", self -> self.scene.isActive())
                .setMetaData(Janitor.MetaData.HELP, "active: Whether the scene was active when it was read; read-only.");
        DISPATCH.addVoidMethod("activate", (self, process, args) -> {
            args.require(0);
            HueModule.call(process, () -> {
                self.client.recall(self.scene);
                return null;
            });
        }).setMetaData(Janitor.MetaData.HELP, "activate(): Sets the lights of the room or zone as stored in the scene.");
    }

    private final @NotNull HueClient client;
    private final @NotNull Scene scene;

    HueScene(final @NotNull HueClient client, final @NotNull Scene scene) {
        super(DISPATCH);
        this.client = client;
        this.scene = scene;
    }

    public @NotNull String getId() {
        return scene.getId();
    }

    public @NotNull String getName() {
        return scene.getName();
    }

    @Override
    public String toString() {
        return scene.toString();
    }
}
