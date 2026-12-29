// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.types.JanitorCleanupRequired;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.modules.hue.client.Home;
import com.eischet.janitor.modules.hue.client.HueClient;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Function;

/** A Hue bridge, as scripts see it. Every method reads the current state from the bridge with one request. */
public class HueBridge extends JanitorComposed<HueBridge> implements JanitorCleanupRequired {

    public static final DispatchTable<HueBridge> DISPATCH = new DispatchTable<>(HueBridge.class);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "A Hue bridge, returned by hue.connect. Every method reads the current state from the bridge.");
        DISPATCH.addMethod("lights", (self, process, args) -> {
            args.require(0);
            return Janitor.list(self.allLights(self.read(process)));
        }).setMetaData(Janitor.MetaData.HELP, "lights(): Returns a list of all lights.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.listOf(ScriptType.of(HueLight.DISPATCH)));
        DISPATCH.addMethod("groups", (self, process, args) -> {
            args.require(0);
            return Janitor.list(self.allGroups(self.read(process)));
        }).setMetaData(Janitor.MetaData.HELP, "groups(): Returns a list of all rooms and zones, rooms first.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.listOf(ScriptType.of(HueGroup.DISPATCH)));
        DISPATCH.addMethod("scenes", (self, process, args) -> {
            args.require(0);
            return Janitor.list(self.allScenes(self.read(process)));
        }).setMetaData(Janitor.MetaData.HELP, "scenes(): Returns a list of all scenes of all rooms and zones.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.listOf(ScriptType.of(HueScene.DISPATCH)));
        DISPATCH.addMethod("light", (self, process, args) -> {
            args.require(1);
            return find(process, args.getRequiredStringValue(0), self.allLights(self.read(process)), HueLight::getId, HueLight::getName);
        }).setMetaData(Janitor.MetaData.HELP, "light(name): Returns the light with that name, regardless of case, or that ID; null if there is none, an error if there are several with that name.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(HueLight.DISPATCH));
        DISPATCH.addMethod("group", (self, process, args) -> {
            args.require(1);
            return find(process, args.getRequiredStringValue(0), self.allGroups(self.read(process)), HueGroup::getId, HueGroup::getName);
        }).setMetaData(Janitor.MetaData.HELP, "group(name): Returns the room or zone with that name, regardless of case, or that ID; null if there is none, an error if there are several with that name.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(HueGroup.DISPATCH));
        DISPATCH.addVoidMethod("close", (self, process, args) -> {
            args.require(0);
            self.janitorCleanup();
        }).setMetaData(Janitor.MetaData.HELP, "close(): Closes the connection to the bridge. Happens automatically when the script ends.");
    }

    private final @NotNull HueClient client;

    /**
     * Wraps a client.
     * @param client the client, which is closed along with this object
     */
    public HueBridge(final @NotNull HueClient client) {
        super(DISPATCH);
        this.client = client;
    }

    private Home read(final JanitorScriptProcess process) throws JanitorRuntimeException {
        return HueModule.call(process, client::read);
    }

    private List<HueLight> allLights(final Home home) {
        return home.getLights().stream().map(light -> new HueLight(client, light)).toList();
    }

    private List<HueGroup> allGroups(final Home home) {
        return home.getGroups().stream().map(group -> new HueGroup(client, home, group)).toList();
    }

    private List<HueScene> allScenes(final Home home) {
        return home.getScenes().stream().map(scene -> new HueScene(client, scene)).toList();
    }

    /**
     * Finds an object by ID or name.
     * @return the object, or null for scripts if there is none
     * @throws JanitorArgumentException if several have the name
     */
    static <T extends JanitorObject> @NotNull JanitorObject find(final JanitorScriptProcess process, final String nameOrId, final List<T> all,
                                                                final Function<T, String> id, final Function<T, String> name) throws JanitorArgumentException {
        for (final T candidate : all) {
            if (id.apply(candidate).equals(nameOrId)) {
                return candidate;
            }
        }
        final List<T> found = all.stream().filter(candidate -> name.apply(candidate).equalsIgnoreCase(nameOrId.strip())).toList();
        if (found.size() > 1) {
            throw new JanitorArgumentException(process, "there are " + found.size() + " named \"" + nameOrId + "\", use the ID instead: "
                    + String.join(", ", found.stream().map(id).toList()));
        }
        return found.isEmpty() ? Janitor.NULL : found.getFirst();
    }

    @Override
    public void janitorCleanup() {
        client.close();
    }
}
