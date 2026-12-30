package com.splitwisepro;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExpenseApiTest extends ApiTest {

    @Test
    void equalSplitUpdatesBalancesAndSimplifiedDebts() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        TestUser cara = register("Cara");
        String groupId = createGroup(asha, ben, cara);
        addExpense(asha, groupId, equalExpense("Dinner", "300", asha, asha, ben, cara));
        addExpense(ben, groupId, equalExpense("Taxi", "90", ben, asha, ben, cara));

        expectBalance(asha, groupId, 170.0);
        expectBalance(ben, groupId, -40.0);
        expectBalance(cara, groupId, -130.0);
        get(asha, "/api/groups/" + groupId)
                .andExpect(jsonPath("$.debts.length()").value(2))
                .andExpect(jsonPath("$.debts[0].from.name").value("Cara"))
                .andExpect(jsonPath("$.debts[0].to.name").value("Asha"))
                .andExpect(jsonPath("$.debts[0].amount").value(130.0))
                .andExpect(jsonPath("$.debts[1].from.name").value("Ben"))
                .andExpect(jsonPath("$.debts[1].amount").value(40.0));
    }

    @Test
    void customAmountsMustAddUp() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha, ben);
        post(asha, "/api/groups/" + groupId + "/expenses", exact(asha, ben, "100", "70", "29.99"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("99.99")));
        addExpense(asha, groupId, exact(asha, ben, "100", "70", "30"));
        expectBalance(ben, groupId, -30.0);
    }

    @Test
    void editingReplacesTheOldSplitAndDeletingUndoesIt() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha, ben);
        String path = "/api/groups/" + groupId + "/expenses/";
        String id = addExpense(asha, groupId, equalExpense("Dinner", "100", asha, asha, ben));
        put(asha, path + id, exact(asha, ben, "80", "20", "60"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.splits.length()").value(2));
        expectBalance(ben, groupId, -60.0);
        delete(ben, path + id).andExpect(status().isForbidden());
        delete(asha, path + id).andExpect(status().isNoContent());
        expectBalance(ben, groupId, 0.0);
    }

    @Test
    void rejectsBadInputAndPeopleOutsideTheGroup() throws Exception {
        TestUser asha = register("Asha");
        TestUser eve = register("Eve");
        String path = "/api/groups/" + createGroup(asha) + "/expenses";
        post(asha, path, equalExpense("Bad", "-5", asha, asha)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
        post(asha, path, equalExpense("Bad", "1.234", asha, asha)).andExpect(status().isBadRequest());
        post(asha, path, equalExpense("Bad", "10", asha)).andExpect(status().isBadRequest());
        post(asha, path, equalExpense("Bad", "10", asha, asha, eve)).andExpect(status().isBadRequest());
        post(asha, path, equalExpense("Bad", "10", eve, asha)).andExpect(status().isBadRequest());
        post(asha, path, equalExpense("Bad", "10", asha, asha, asha)).andExpect(status().isBadRequest());
        post(asha, path, "{\"splitType\": \"NOPE\"}").andExpect(status().isBadRequest());
        post(eve, path, equalExpense("Bad", "10", eve, eve)).andExpect(status().isNotFound());
    }

    @Test
    void membersCannotLeaveOrBeRemovedWithAnOpenBalance() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha, ben);
        addExpense(asha, groupId, equalExpense("Dinner", "100", asha, asha, ben));
        delete(ben, "/api/groups/" + groupId + "/members/" + ben.id()).andExpect(status().isConflict());
        delete(asha, "/api/groups/" + groupId + "/members/" + ben.id()).andExpect(status().isConflict());
    }

    @Test
    void anExpenseIsFrozenOnceSomeoneInItHasLeft() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha, ben);
        String id = addExpense(asha, groupId, equalExpense("Dinner", "100", asha, asha, ben));
        addExpense(ben, groupId, equalExpense("Lunch", "100", ben, asha, ben));
        delete(ben, "/api/groups/" + groupId + "/members/" + ben.id()).andExpect(status().isNoContent());
        delete(asha, "/api/groups/" + groupId + "/expenses/" + id).andExpect(status().isConflict());
        get(asha, "/api/expenses?groupId=" + groupId)
                .andExpect(jsonPath("$.items[0].splits.length()").value(2));
    }

    @Test
    void historyIsFilteredAndLimitedToOwnGroups() throws Exception {
        TestUser asha = register("Asha");
        TestUser eve = register("Eve");
        String groupId = createGroup(asha);
        addExpense(asha, groupId, equalExpense("Dinner 100%", "10", asha, asha));
        addExpense(asha, groupId, equalExpense("Lunch", "20", asha, asha));
        get(asha, "/api/expenses").andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].description").value("Lunch"));
        get(asha, "/api/expenses?q=DINNER").andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/expenses")
                        .param("q", "%").header("Authorization", "Bearer " + asha.token()))
                .andExpect(jsonPath("$.totalItems").value(1));
        get(asha, "/api/expenses?category=RENT").andExpect(jsonPath("$.totalItems").value(0));
        get(asha, "/api/expenses?from=" + LocalDate.now().plusDays(1)).andExpect(jsonPath("$.totalItems").value(0));
        get(eve, "/api/expenses?groupId=" + groupId).andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void askingForAPageThatNoLongerExistsReturnsTheLastOne() throws Exception {
        TestUser asha = register("Asha");
        String groupId = createGroup(asha);
        addExpense(asha, groupId, equalExpense("Dinner", "10", asha, asha));
        get(asha, "/api/expenses?page=1")
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.page").value(0));
    }

    private static String exact(TestUser payer, TestUser other, String amount, String payerShare, String otherShare) {
        return """
                {"description": "Hotel", "category": "TRAVEL", "amount": %s, "paidBy": "%s", "splitType": "EXACT",
                 "date": "%s", "splits": [{"userId": "%s", "amount": %s}, {"userId": "%s", "amount": %s}]}"""
                .formatted(amount, payer.id(), LocalDate.now(), payer.id(), payerShare, other.id(), otherShare);
    }
}
