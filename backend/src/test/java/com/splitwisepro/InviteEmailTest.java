package com.splitwisepro;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InviteEmailTest extends ApiTest {

    @Value("${test.mailbox-url}")
    private String mailbox;

    @Test
    void someoneWithoutAnAccountIsEmailed() throws Exception {
        TestUser asha = register("Asha");
        String groupId = createGroup(asha);
        String email = "new-" + UUID.randomUUID() + "@example.com";
        inviteByEmail(asha, groupId, email).andExpect(jsonPath("$.emailSent").value(true));

        List<String> ids = emailsTo(email);
        assertThat(ids).hasSize(1);
        String message = fetch("/api/v1/message/" + ids.getFirst());
        assertThat(JsonPath.<String>read(message, "$.Subject")).isEqualTo("Asha invited you to Goa Trip");
        assertThat(JsonPath.<String>read(message, "$.Text")).contains(email, "http://localhost:3000/groups");
    }

    @Test
    void namesCannotInjectHtmlOrHeaders() throws Exception {
        TestUser asha = register("Asha");
        String groupId = read(post(asha, "/api/groups", """
                {"name": "<b>Trip</b>\\r\\nBcc: x@example.com", "currency": "INR"}"""), "$.id");
        String email = "new-" + UUID.randomUUID() + "@example.com";
        inviteByEmail(asha, groupId, email).andExpect(jsonPath("$.emailSent").value(true));

        String message = fetch("/api/v1/message/" + emailsTo(email).getFirst());
        assertThat(JsonPath.<String>read(message, "$.HTML")).contains("&lt;b&gt;Trip").doesNotContain("<b>Trip");
        assertThat(JsonPath.<List<?>>read(message, "$.Bcc")).isEmpty();
    }

    @Test
    void pendingInvitesCanBeSentAgainByMembersOnly() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        TestUser eve = register("Eve");
        String groupId = createGroup(asha);
        String inviteId = invite(asha, groupId, ben.email());
        String path = "/api/groups/" + groupId + "/invites/" + inviteId + "/resend";

        post(asha, path, null).andExpect(status().isOk()).andExpect(jsonPath("$.emailSent").value(true));
        assertThat(emailsTo(ben.email())).hasSize(2);
        post(eve, path, null).andExpect(status().isNotFound());
        post(ben, "/api/invites/" + inviteId + "/accept", null).andExpect(status().isNoContent());
        post(asha, path, null).andExpect(status().isNotFound());
    }

    @Test
    void oneAccountCannotFloodPeopleWithEmail() throws Exception {
        TestUser asha = register("Asha");
        String groupId = createGroup(asha);
        String email = "new-" + UUID.randomUUID() + "@example.com";
        String inviteId = invite(asha, groupId, email);
        String path = "/api/groups/" + groupId + "/invites/" + inviteId + "/resend";
        for (int i = 0; i < 19; i++) {
            post(asha, path, null).andExpect(jsonPath("$.emailSent").value(true));
        }
        post(asha, path, null).andExpect(status().isOk()).andExpect(jsonPath("$.emailSent").value(false));
        assertThat(emailsTo(email)).hasSize(20);
    }

    private ResultActions inviteByEmail(TestUser from, String groupId,
            String email) throws Exception {
        return post(from, "/api/groups/" + groupId + "/invites", """
                {"email": "%s"}""".formatted(email)).andExpect(status().isCreated());
    }

    private List<String> emailsTo(String email) throws Exception {
        return JsonPath.read(fetch("/api/v1/search?query=to:" + email), "$.messages[*].ID");
    }

    private String fetch(String path) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create(mailbox + path)).build(),
                    HttpResponse.BodyHandlers.ofString()).body();
        }
    }
}
