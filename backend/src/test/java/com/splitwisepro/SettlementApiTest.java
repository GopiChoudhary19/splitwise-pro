package com.splitwisepro;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SettlementApiTest extends ApiTest {

    @Test
    void payingClearsTheDebtAndDeletingThePaymentRestoresIt() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha, ben);
        String path = "/api/groups/" + groupId + "/settlements";
        addExpense(asha, groupId, equalExpense("Dinner", "100", asha, asha, ben));

        String id = read(post(ben, path, payment(ben, asha, "50")).andExpect(status().isCreated()), "$.id");
        expectBalance(asha, groupId, 0.0);
        get(ben, "/api/groups/" + groupId).andExpect(jsonPath("$.debts.length()").value(0));
        get(asha, path).andExpect(jsonPath("$[0].from.name").value("Ben"))
                .andExpect(jsonPath("$[0].amount").value(50.0));
        get(asha, "/api/notifications").andExpect(jsonPath("$.items[0].message")
                .value("Ben paid you INR 50.00 in Goa Trip."));

        delete(ben, path + "/" + id).andExpect(status().isNoContent());
        expectBalance(ben, groupId, -50.0);
    }

    @Test
    void onlyThePeopleInvolvedCanRecordAPayment() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        TestUser cara = register("Cara");
        TestUser eve = register("Eve");
        String path = "/api/groups/" + createGroup(asha, ben, cara) + "/settlements";
        post(cara, path, payment(ben, asha, "50")).andExpect(status().isForbidden());
        post(ben, path, payment(ben, ben, "50")).andExpect(status().isBadRequest());
        post(ben, path, payment(ben, eve, "50")).andExpect(status().isBadRequest());
        post(ben, path, payment(ben, asha, "0")).andExpect(status().isBadRequest());
        post(eve, path, payment(eve, asha, "50")).andExpect(status().isNotFound());
        get(eve, path).andExpect(status().isNotFound());
    }

    @Test
    void remindersReachTheDebtorOncePerDay() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha, ben);
        String path = "/api/groups/" + groupId + "/reminders";
        String aboutBen = "{\"userId\": \"" + ben.id() + "\"}";
        post(asha, path, aboutBen).andExpect(status().isBadRequest());
        addExpense(asha, groupId, equalExpense("Dinner", "100", asha, asha, ben));
        post(asha, path, aboutBen).andExpect(status().isNoContent());
        post(asha, path, aboutBen).andExpect(status().isTooManyRequests());
        get(ben, "/api/notifications")
                .andExpect(jsonPath("$.items[0].type").value("PAYMENT_REMINDER"))
                .andExpect(jsonPath("$.items[0].message").value(containsString("pay INR 50.00")));
    }

    private static String payment(TestUser from, TestUser to, String amount) {
        return """
                {"from": "%s", "to": "%s", "amount": %s, "note": "UPI"}""".formatted(from.id(), to.id(), amount);
    }
}
