package com.splitwisepro;

import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the whole API against real PostgreSQL and Redis containers. Every test registers its own users. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class ApiTest {

    protected static final String PASSWORD = "correct-horse-battery";

    public record TestUser(String id, String name, String email, String token) {
    }

    @Autowired
    protected MockMvc mvc;

    protected TestUser register(String name) throws Exception {
        String email = name.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        String body = call(null, HttpMethod.POST, "/api/auth/register", """
                {"name": "%s", "email": "%s", "password": "%s"}""".formatted(name, email, PASSWORD))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new TestUser(JsonPath.read(body, "$.user.id"), name, email, JsonPath.read(body, "$.accessToken"));
    }

    /** Creates an INR group owned by the first user, with everyone else as members. Returns its id. */
    protected String createGroup(TestUser owner, TestUser... others) throws Exception {
        String groupId = read(post(owner, "/api/groups", """
                {"name": "Goa Trip", "currency": "INR"}""").andExpect(status().isCreated()), "$.id");
        for (TestUser other : others) {
            String inviteId = invite(owner, groupId, other.email());
            post(other, "/api/invites/" + inviteId + "/accept", null).andExpect(status().isNoContent());
        }
        return groupId;
    }

    /** An expense of today, paid by one person and split equally between the given people. */
    protected static String equalExpense(String description, String amount, TestUser paidBy, TestUser... people) {
        String splits = Stream.of(people).map(p -> "{\"userId\": \"" + p.id() + "\"}")
                .collect(Collectors.joining(","));
        return """
                {"description": "%s", "category": "FOOD", "amount": %s, "paidBy": "%s", "splitType": "EQUAL",
                 "date": "%s", "splits": [%s]}""".formatted(description, amount, paidBy.id(), LocalDate.now(), splits);
    }

    protected String addExpense(TestUser by, String groupId, String json) throws Exception {
        return read(post(by, "/api/groups/" + groupId + "/expenses", json).andExpect(status().isCreated()), "$.id");
    }

    protected ResultActions expectBalance(TestUser user, String groupId, double balance) throws Exception {
        return get(user, "/api/groups").andExpect(
                jsonPath("$[?(@.id == '" + groupId + "')].myBalance").value(balance));
    }

    protected String invite(TestUser from, String groupId, String email) throws Exception {
        return read(post(from, "/api/groups/" + groupId + "/invites", """
                {"email": "%s"}""".formatted(email)).andExpect(status().isCreated()), "$.invite.id");
    }

    protected ResultActions get(TestUser user, String path) throws Exception {
        return call(user, HttpMethod.GET, path, null);
    }

    protected ResultActions post(TestUser user, String path, String json) throws Exception {
        return call(user, HttpMethod.POST, path, json);
    }

    protected ResultActions put(TestUser user, String path, String json) throws Exception {
        return call(user, HttpMethod.PUT, path, json);
    }

    protected ResultActions delete(TestUser user, String path) throws Exception {
        return call(user, HttpMethod.DELETE, path, null);
    }

    protected static <T> T read(ResultActions result, String jsonPath) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), jsonPath);
    }

    private ResultActions call(TestUser user, HttpMethod method, String path, String json) throws Exception {
        MockHttpServletRequestBuilder request = request(method, path);
        if (user != null) {
            request.header("Authorization", "Bearer " + user.token());
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }
}
