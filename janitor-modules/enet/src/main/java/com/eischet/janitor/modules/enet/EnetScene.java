// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.modules.enet.client.EnetClient;
import com.eischet.janitor.modules.enet.client.Scene;
import org.jetbrains.annotations.NotNull;

/** A scene, as scripts see it. */
public class EnetScene extends JanitorComposed<EnetScene> {

    public static final DispatchTable<EnetScene> DISPATCH = new DispatchTable<>(EnetScene.class);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "A scene of an eNet server.");
        DISPATCH.addStringProperty("id", EnetScene::getId)
                .setMetaData(Janitor.MetaData.HELP, "id: The ID; read-only.");
        DISPATCH.addStringProperty("name", EnetScene::getName)
                .setMetaData(Janitor.MetaData.HELP, "name: The name; read-only.");
        DISPATCH.addBooleanProperty("automatic", self -> self.scene.automatic())
                .setMetaData(Janitor.MetaData.HELP, "automatic: True if the server created the scene itself, e.g. to turn off all lights of a room; such names start with \"~\"; read-only.");
        DISPATCH.addVoidMethod("activate", (self, process, args) -> {
            args.require(0);
            EnetModule.command(process, () -> self.client.activate(self.scene));
        }).setMetaData(Janitor.MetaData.HELP, "activate(): Activates the scene.");
    }

    private final @NotNull EnetClient client;
    private final @NotNull Scene scene;

    EnetScene(final @NotNull EnetClient client, final @NotNull Scene scene) {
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
