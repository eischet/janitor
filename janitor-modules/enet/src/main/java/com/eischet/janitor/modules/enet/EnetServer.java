// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.types.JanitorCleanupRequired;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.modules.enet.client.EnetClient;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Function;

/** An eNet server, as scripts see it. */
public class EnetServer extends JanitorComposed<EnetServer> implements JanitorCleanupRequired {

    public static final DispatchTable<EnetServer> DISPATCH = new DispatchTable<>(EnetServer.class);

    static {
        DISPATCH.setMetaData(Janitor.MetaData.HELP, "An eNet server, returned by enet.connect.");
        DISPATCH.addMethod("channels", (self, process, args) -> {
            args.require(0);
            return Janitor.list(self.allChannels(process));
        }).setMetaData(Janitor.MetaData.HELP, "channels(): Returns a list of all channels, i.e. lamps, sockets and blinds, with the state the server knows now. Unused channels and sensors are left out.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.listOf(ScriptType.of(EnetChannel.DISPATCH)));
        DISPATCH.addMethod("channel", (self, process, args) -> {
            args.require(1);
            return find(process, args.getRequiredStringValue(0), self.allChannels(process), EnetChannel::getId, EnetChannel::getName);
        }).setMetaData(Janitor.MetaData.HELP, "channel(name): Returns the channel with that name, regardless of case, or that ID; null if there is none, an error if there are several with that name. Reads all channels, so call channels() once to use several.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(EnetChannel.DISPATCH));
        DISPATCH.addMethod("scenes", (self, process, args) -> {
            args.require(0);
            return Janitor.list(self.allScenes(process));
        }).setMetaData(Janitor.MetaData.HELP, "scenes(): Returns a list of all scenes, including those the server created itself (automatic).")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.listOf(ScriptType.of(EnetScene.DISPATCH)));
        DISPATCH.addMethod("scene", (self, process, args) -> {
            args.require(1);
            return find(process, args.getRequiredStringValue(0), self.allScenes(process), EnetScene::getId, EnetScene::getName);
        }).setMetaData(Janitor.MetaData.HELP, "scene(name): Returns the scene with that name, regardless of case, or that ID; null if there is none, an error if there are several with that name.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.of(EnetScene.DISPATCH));
        DISPATCH.addVoidMethod("close", (self, process, args) -> {
            args.require(0);
            self.janitorCleanup();
        }).setMetaData(Janitor.MetaData.HELP, "close(): Logs out and closes the connection. Happens automatically when the script ends.");
    }

    private final @NotNull EnetClient client;

    /**
     * Wraps a client.
     * @param client the client, which is closed along with this object
     */
    public EnetServer(final @NotNull EnetClient client) {
        super(DISPATCH);
        this.client = client;
    }

    private List<EnetChannel> allChannels(final JanitorScriptProcess process) throws JanitorRuntimeException {
        return EnetModule.call(process, client::channels).stream().map(channel -> new EnetChannel(client, channel)).toList();
    }

    private List<EnetScene> allScenes(final JanitorScriptProcess process) throws JanitorRuntimeException {
        return EnetModule.call(process, client::scenes).stream().map(scene -> new EnetScene(client, scene)).toList();
    }

    /**
     * Finds an object by ID or name.
     * @return the object, or null for scripts if there is none
     * @throws JanitorArgumentException if several have the name
     */
    private static <T extends JanitorObject> @NotNull JanitorObject find(final JanitorScriptProcess process, final String nameOrId, final List<T> all,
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
