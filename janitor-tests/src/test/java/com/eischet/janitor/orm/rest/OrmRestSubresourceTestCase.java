// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import com.eischet.dbxs.exceptions.DatabaseError;
import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.builtin.JList;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.orm.filter.FilterExpression;
import com.eischet.janitor.orm.filter.FilterOperator;
import com.eischet.janitor.orm.ref.ForeignKeyInteger;
import com.eischet.janitor.orm.rest.OrmRestRelationsFixture.RelationsCollection;
import com.eischet.janitor.orm.rest.OrmRestRelationsFixture.Task;
import com.eischet.janitor.orm.rest.OrmRestRelationsFixture.Team;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The entities below another entity: {@code /teams/{id}/tasks}. */
public class OrmRestSubresourceTestCase extends JanitorTest {

    private RelationsCollection collection;
    private OrmRestHandler<Object> handler;
    private long alpha;
    private long beta;

    @BeforeEach
    void setUp() throws DatabaseError {
        collection = OrmRestRelationsFixture.newCollection();
        collection.getDataManager().executeTransaction(conn -> {
            final Team a = team("alpha", "Alpha");
            collection.getTeamDao().insert(conn, a);
            final Team b = team("beta", "Beta");
            collection.getTeamDao().insert(conn, b);
            alpha = a.getId();
            beta = b.getId();
            task(conn, "write", "Write", a);
            task(conn, "test", "Test", a);
            task(conn, "ship", "Ship", a);
            task(conn, "plan", "Plan", b);
        });
        handler = OrmRestHandler.of(collection, RestPolicy.allowAll());
    }

    private static Team team(final String key, final String name) {
        final Team team = new Team();
        team.setKey(key);
        team.setName(name);
        return team;
    }

    private void task(final com.eischet.dbxs.DatabaseConnection conn, final String key, final String name, final Team team) throws DatabaseError {
        final Task task = new Task(collection);
        task.setKey(key);
        task.setName(name);
        task.setTeam(new ForeignKeyInteger<>(team.getId(), collection.getTeamDao()));
        collection.getTaskDao().insert(conn, task);
    }

    private RestResponse send(final OrmRestHandler<Object> h, final String method, final String path, final @Nullable String body, final String... params) {
        final Map<String, List<String>> query = new HashMap<>();
        for (int i = 0; i < params.length; i += 2) {
            query.put(params[i], List.of(params[i + 1]));
        }
        return h.handle(new RestRequest<>(method, path, query, Map.of(), body, null));
    }

    private RestResponse get(final String path, final String... params) {
        return send(handler, "GET", path, null, params);
    }

    private static List<String> keys(final RestResponse response) throws Exception {
        final JList items = (JList) Janitor.current().parseJsonToMap(response.getBody()).get(Janitor.string("items"));
        return items.stream().map(item -> String.valueOf(((JMap) item).get(Janitor.string("key")).janitorGetHostValue())).toList();
    }

    private static long total(final RestResponse response) throws Exception {
        return ((Number) Janitor.current().parseJsonToMap(response.getBody()).get(Janitor.string("total")).janitorGetHostValue()).longValue();
    }

    private int taskCount() throws Exception {
        return (int) total(get("/tasks"));
    }

    // --- listing ---

    @Test
    public void listsOnlyTheEntitiesOfTheParent() throws Exception {
        final RestResponse response = get("/teams/" + alpha + "/tasks");
        assertEquals(200, response.getStatus(), response.getBody());
        assertEquals(List.of("ship", "test", "write"), keys(response), "in the order of the key, as everywhere");
        assertEquals(3, total(response));
        assertEquals(List.of("plan"), keys(get("/teams/" + beta + "/tasks")));
        assertTrue(response.getBody().replaceAll("\\s", "").contains("\"team\":\"alpha\""), "a reference to a team is its key");
    }

    @Test
    public void filterSortAndPagingWorkWithinTheParent() throws Exception {
        assertEquals(List.of("write", "test", "ship"), keys(get("/teams/" + alpha + "/tasks", "sort", "-key")));
        assertEquals(List.of("test"), keys(get("/teams/" + alpha + "/tasks", "page", "1", "size", "1")));
        final RestResponse filtered = get("/teams/" + alpha + "/tasks", "filter", "{\"field\":\"name\",\"operator\":\"contains\",\"valueString\":\"s\"}");
        assertEquals(List.of("ship", "test"), keys(filtered));
        assertEquals(2, total(filtered), "the total is the one of the parent's entities that match");
        assertEquals(400, get("/teams/" + alpha + "/tasks", "sort", "nope").getStatus());
    }

    @Test
    public void unknownParentsAndPathsAreNotFound() {
        assertEquals(404, get("/teams/999999/tasks").getStatus());
        assertEquals(400, get("/teams/abc/tasks").getStatus());
        assertEquals(404, get("/teams/" + alpha + "/nothing").getStatus());
        assertEquals(404, get("/members/1/tasks").getStatus(), "there is no such path below members");
        assertEquals(404, get("/teams/by-key/alpha/tasks").getStatus(), "parents are addressed by id");
    }

    @Test
    public void onlyTheMethodsOfTheChildAreAllowed() {
        final RestResponse response = send(handler, "PUT", "/teams/" + alpha + "/tasks", "{}");
        assertEquals(405, response.getStatus());
        assertEquals("GET, POST", response.getHeaders().get("Allow"));
        assertEquals(405, send(handler, "DELETE", "/teams/" + alpha + "/tasks", null).getStatus());
    }

    // --- policy ---

    @Test
    public void bothEntitiesAreAskedBeforeAnythingIsListed() {
        assertEquals(401, send(OrmRestHandler.of(collection, (principal, entity, operation) -> !entity.getPath().equals("teams")), "GET", "/teams/" + alpha + "/tasks", null).getStatus(), "getting the team is not permitted");
        assertEquals(401, send(OrmRestHandler.of(collection, (principal, entity, operation) -> !entity.getPath().equals("tasks")), "GET", "/teams/" + alpha + "/tasks", null).getStatus(), "listing the tasks is not permitted");
        assertEquals(401, send(OrmRestHandler.of(collection, (principal, entity, operation) -> !(entity.getPath().equals("tasks") && operation == RestOperation.CREATE)), "POST", "/teams/" + alpha + "/tasks", "{\"name\":\"x\"}").getStatus());
    }

    private RestPolicy<Object> restrict(final String path, final FilterExpression restriction) {
        return new RestPolicy<Object>() {
            @Override public boolean permits(final @Nullable Object principal, final @NotNull ApiEntity entity, final @NotNull RestOperation operation) { return true; }
            @Override public @Nullable FilterExpression restriction(final @Nullable Object principal, final @NotNull ApiEntity entity) { return entity.getPath().equals(path) ? restriction : null; }
        };
    }

    @Test
    public void restrictionsOfBothEntitiesApply() throws Exception {
        final OrmRestHandler<Object> noBeta = OrmRestHandler.of(collection, restrict("teams", FilterExpression.from("key", FilterOperator.EQ, "alpha")));
        assertEquals(200, send(noBeta, "GET", "/teams/" + alpha + "/tasks", null).getStatus());
        assertEquals(404, send(noBeta, "GET", "/teams/" + beta + "/tasks", null).getStatus(), "a parent that is not visible is not found");
        assertEquals(404, send(noBeta, "POST", "/teams/" + beta + "/tasks", "{\"name\":\"x\"}").getStatus());

        final OrmRestHandler<Object> onlyS = OrmRestHandler.of(collection, restrict("tasks", FilterExpression.from("name", FilterOperator.STARTSWITH, "S")));
        assertEquals(List.of("ship"), keys(send(onlyS, "GET", "/teams/" + alpha + "/tasks", null)));
    }

    // --- creating ---

    @Test
    public void createsAnEntityBelowTheParent() throws Exception {
        final RestResponse response = send(handler, "POST", "/teams/" + alpha + "/tasks", "{\"key\":\"deploy\",\"name\":\"Deploy\"}");
        assertEquals(201, response.getStatus(), response.getBody());
        final long id = ((Number) Janitor.current().parseJsonToMap(response.getBody()).get(Janitor.string("id")).janitorGetHostValue()).longValue();
        assertEquals("../../tasks/" + id, response.getHeaders().get("Location"), "the entity is at its own path, relative to the request");
        assertTrue(response.getBody().replaceAll("\\s", "").contains("\"team\":\"alpha\""), response.getBody());
        assertEquals(List.of("deploy", "ship", "test", "write"), keys(get("/teams/" + alpha + "/tasks")));
        assertEquals(200, get("/tasks/" + id).getStatus());
    }

    @Test
    public void theBodyMayRepeatTheParentButNotNameAnother() throws Exception {
        assertEquals(201, send(handler, "POST", "/teams/" + alpha + "/tasks", "{\"name\":\"one\",\"team\":" + alpha + "}").getStatus(), "the id");
        assertEquals(201, send(handler, "POST", "/teams/" + alpha + "/tasks", "{\"name\":\"two\",\"team\":\"alpha\"}").getStatus(), "the key");
        assertEquals(201, send(handler, "POST", "/teams/" + alpha + "/tasks", "{\"name\":\"three\",\"team\":null}").getStatus(), "nothing");
        final int before = taskCount();
        assertEquals(400, send(handler, "POST", "/teams/" + alpha + "/tasks", "{\"name\":\"x\",\"team\":" + beta + "}").getStatus());
        assertEquals(400, send(handler, "POST", "/teams/" + alpha + "/tasks", "{\"name\":\"x\",\"team\":\"beta\"}").getStatus());
        assertEquals(before, taskCount(), "nothing was created");
    }

    @Test
    public void theLocationOfPlainCreatesStaysTheSame() throws Exception {
        final RestResponse response = send(handler, "POST", "/tasks", "{\"name\":\"plain\"}");
        assertEquals(201, response.getStatus(), response.getBody());
        assertTrue(response.getHeaders().get("Location").matches("tasks/\\d+"), response.getHeaders().get("Location"));
        assertTrue(response.getBody().replaceAll("\\s", "").contains("\"team\":null"));
    }

    @Test
    public void aSubresourceCanHangOnAPlainIdOfTheParent() throws Exception {
        final long write = ((Number) Janitor.current().parseJsonToMap(get("/tasks/by-key/write").getBody()).get(Janitor.string("id")).janitorGetHostValue()).longValue();
        final long plan = ((Number) Janitor.current().parseJsonToMap(get("/tasks/by-key/plan").getBody()).get(Janitor.string("id")).janitorGetHostValue()).longValue();
        final RestResponse created = send(handler, "POST", "/tasks/" + write + "/notes", "{\"key\": \"n1\", \"text\": \"first\"}");
        assertEquals(201, created.getStatus(), created.getBody());
        assertTrue(created.getBody().replaceAll("\\s", "").contains("\"taskId\":" + write), "the id of the parent comes from the path: " + created.getBody());
        assertEquals(201, send(handler, "POST", "/tasks/" + plan + "/notes", "{\"key\": \"n2\", \"text\": \"other\"}").getStatus());
        assertEquals(List.of("n1"), keys(get("/tasks/" + write + "/notes")));
        assertEquals(400, send(handler, "POST", "/tasks/" + write + "/notes", "{\"key\": \"n3\", \"taskId\": " + plan + "}").getStatus(), "the body cannot name another parent");
        assertEquals(404, get("/tasks/999999/notes").getStatus());
        assertTrue(Janitor.current().parseJsonToMap(get("/openapi.json").getBody()).toString().contains("/tasks/{id}/notes"));
    }

    @Test
    public void theHostCanStoreANewEntityItself() throws Exception {
        final RestPolicy<Object> policy = new RestPolicy<>() {
            @Override public boolean permits(final @Nullable Object user, final @NotNull ApiEntity entity, final @NotNull RestOperation operation) { return true; }

            @Override
            public @Nullable com.eischet.janitor.orm.entity.OrmEntity insert(final @Nullable Object user, final @NotNull ApiEntity entity,
                                                                            final @NotNull com.eischet.janitor.orm.entity.OrmEntity instance,
                                                                            final @NotNull com.eischet.dbxs.DatabaseConnection conn) throws DatabaseError {
                if (!(instance instanceof Task task)) {
                    return null;
                }
                if ("no".equals(task.getKey())) {
                    throw new RestRejection(422, "not this one");
                }
                task.setName(task.getName() + " (stored by the host)");
                collection.getTaskDao().insert(conn, task);
                return task;
            }
        };
        final OrmRestHandler<Object> hosted = OrmRestHandler.of(collection, policy);
        final RestResponse created = send(hosted, "POST", "/teams/" + alpha + "/tasks", "{\"key\": \"host\", \"name\": \"Host\"}");
        assertEquals(201, created.getStatus(), created.getBody());
        assertTrue(created.getBody().contains("Host (stored by the host)"), created.getBody());
        assertEquals(422, send(hosted, "POST", "/teams/" + alpha + "/tasks", "{\"key\": \"no\", \"name\": \"No\"}").getStatus());
        assertFalse(keys(get("/teams/" + alpha + "/tasks")).contains("no"));
    }

    @Test
    public void theHostCanApplyTheBodyItself() throws Exception {
        final RestPolicy<Object> policy = new RestPolicy<>() {
            @Override public boolean permits(final @Nullable Object user, final @NotNull ApiEntity entity, final @NotNull RestOperation operation) { return true; }

            @Override
            public boolean applyBody(final @Nullable Object user, final @NotNull ApiFields entity, final @NotNull com.eischet.janitor.orm.entity.OrmObject instance,
                                     final @NotNull JMap values) {
                if (!(instance instanceof Task task)) {
                    return false;
                }
                final String name = String.valueOf(values.get(Janitor.string("name")).janitorGetHostValue());
                if (name.equals("no")) {
                    throw new RestRejection(422, "not this name");
                }
                task.setName(name.toUpperCase()); // the key of the body is left out on purpose
                return true;
            }
        };
        final OrmRestHandler<Object> hosted = OrmRestHandler.of(collection, policy);
        final RestResponse created = send(hosted, "POST", "/teams/" + alpha + "/tasks", "{\"key\": \"applied\", \"name\": \"abc\"}");
        assertEquals(201, created.getStatus(), created.getBody());
        final String body = created.getBody().replaceAll("\s", "");
        assertTrue(body.contains("\"name\":\"ABC\"") && body.contains("\"key\":null") && body.contains("\"team\":\"alpha\""), body);
        assertEquals(422, send(hosted, "POST", "/teams/" + alpha + "/tasks", "{\"name\": \"no\"}").getStatus());
    }
}
