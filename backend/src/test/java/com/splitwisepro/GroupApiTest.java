package com.splitwisepro;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GroupApiTest extends ApiTest {

    @Test
    void creatorBecomesAdminAndInviteeJoinsAsMember() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha, ben);
        get(ben, "/api/groups/" + groupId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("MEMBER"))
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.members[0].role").value("ADMIN"))
                .andExpect(jsonPath("$.members[0].name").value("Asha"));
        get(ben, "/api/groups")
                .andExpect(jsonPath("$[0].memberCount").value(2))
                .andExpect(jsonPath("$[0].myBalance").value(0.0));
    }

    @Test
    void outsidersCannotSeeOrChangeAGroup() throws Exception {
        TestUser asha = register("Asha");
        TestUser eve = register("Eve");
        String path = "/api/groups/" + createGroup(asha);
        get(eve, path).andExpect(status().isNotFound());
        get(eve, path + "/invites").andExpect(status().isNotFound());
        put(eve, path, """
                {"name": "Hacked"}""").andExpect(status().isNotFound());
        post(eve, path + "/invites", """
                {"email": "%s"}""".formatted(eve.email())).andExpect(status().isNotFound());
        get(eve, "/api/groups").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void inviteCanOnlyBeUsedByItsRecipientAndOnlyOnce() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        TestUser eve = register("Eve");
        String inviteId = invite(asha, createGroup(asha), ben.email());
        post(eve, "/api/invites/" + inviteId + "/accept", null).andExpect(status().isNotFound());
        post(ben, "/api/invites/" + inviteId + "/accept", null).andExpect(status().isNoContent());
        post(ben, "/api/invites/" + inviteId + "/accept", null).andExpect(status().isNotFound());
    }

    @Test
    void someoneInvitedBeforeRegisteringFindsTheInvite() throws Exception {
        TestUser asha = register("Asha");
        String groupId = createGroup(asha);
        String email = "future-" + java.util.UUID.randomUUID() + "@example.com";
        invite(asha, groupId, email);
        String token = read(post(null, "/api/auth/register", """
                {"name": "Future", "email": "%s", "password": "%s"}""".formatted(email, PASSWORD)), "$.accessToken");
        get(new TestUser(null, "Future", email, token), "/api/invites")
                .andExpect(jsonPath("$[0].groupName").value("Goa Trip"))
                .andExpect(jsonPath("$[0].invitedBy").value("Asha"));
    }

    @Test
    void duplicateInvitesAreRejectedButDeclinedOnesCanBeSentAgain() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha);
        String inviteId = invite(asha, groupId, ben.email());
        String json = """
                {"email": "%s"}""".formatted(ben.email().toUpperCase());
        post(asha, "/api/groups/" + groupId + "/invites", json).andExpect(status().isConflict());
        post(ben, "/api/invites/" + inviteId + "/decline", null).andExpect(status().isNoContent());
        post(asha, "/api/groups/" + groupId + "/invites", json).andExpect(status().isCreated());
    }

    @Test
    void onlyAdminsManageTheGroupAndTheLastAdminHandsOver() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        TestUser cara = register("Cara");
        String path = "/api/groups/" + createGroup(asha, ben, cara);
        put(ben, path, """
                {"name": "Renamed"}""").andExpect(status().isForbidden());
        delete(ben, path + "/members/" + cara.id()).andExpect(status().isForbidden());
        delete(asha, path + "/members/" + cara.id()).andExpect(status().isNoContent());
        get(cara, path).andExpect(status().isNotFound());

        delete(asha, path + "/members/" + asha.id()).andExpect(status().isNoContent());
        get(ben, path).andExpect(jsonPath("$.myRole").value("ADMIN"));
    }
}
