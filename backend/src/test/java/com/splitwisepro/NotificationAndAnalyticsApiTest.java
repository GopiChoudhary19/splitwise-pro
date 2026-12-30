package com.splitwisepro;

import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationAndAnalyticsApiTest extends ApiTest {

    @Test
    void newExpensesNotifyEveryoneInvolvedExceptTheAuthor() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        TestUser cara = register("Cara");
        String groupId = createGroup(asha, ben, cara);
        addExpense(asha, groupId, equalExpense("Dinner", "1500", asha, asha, ben));

        get(ben, "/api/notifications")
                .andExpect(jsonPath("$.items[0].type").value("EXPENSE_ADDED"))
                .andExpect(jsonPath("$.items[0].message").value(
                        "Asha added \"Dinner\" (INR 1,500.00) in Goa Trip. Your share: INR 750.00."));
        get(cara, "/api/notifications").andExpect(jsonPath("$.items[?(@.type == 'EXPENSE_ADDED')]").isEmpty());
        get(asha, "/api/notifications").andExpect(jsonPath("$.items[?(@.type == 'EXPENSE_ADDED')]").isEmpty());
    }

    @Test
    void notificationsCanOnlyBeReadByTheirOwner() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        createGroup(asha, ben);
        String id = read(get(ben, "/api/notifications").andExpect(jsonPath("$.unreadCount").value(1)),
                "$.items[0].id");
        post(asha, "/api/notifications/" + id + "/read", null).andExpect(status().isNotFound());
        post(ben, "/api/notifications/" + id + "/read", null).andExpect(status().isNoContent());
        get(ben, "/api/notifications").andExpect(jsonPath("$.unreadCount").value(0));
        post(asha, "/api/notifications/read-all", null).andExpect(status().isNoContent());
        get(asha, "/api/notifications").andExpect(jsonPath("$.unreadCount").value(0));
    }

    @Test
    void reportCountsOwnSharesAndIsRefreshedAfterEveryChange() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        String groupId = createGroup(asha, ben);
        YearMonth month = YearMonth.from(LocalDate.now());
        String path = "/api/analytics?month=" + month;

        get(ben, path).andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.months.length()").value(6))
                .andExpect(jsonPath("$.months[5].spent").value(0));

        String id = addExpense(asha, groupId, equalExpense("Dinner", "100", asha, asha, ben));
        // Read twice: the second answer comes from the cache and must be the same.
        for (int i = 0; i < 2; i++) {
            get(ben, path)
                    .andExpect(jsonPath("$.months[5].month").value(month.toString()))
                    .andExpect(jsonPath("$.months[5].spent").value(50.0))
                    .andExpect(jsonPath("$.months[5].paid").value(0))
                    .andExpect(jsonPath("$.categories[0].category").value("FOOD"))
                    .andExpect(jsonPath("$.groups[0].name").value("Goa Trip"));
        }
        get(asha, path).andExpect(jsonPath("$.months[5].paid").value(100.0));

        delete(asha, "/api/groups/" + groupId + "/expenses/" + id).andExpect(status().isNoContent());
        get(ben, path).andExpect(jsonPath("$.months[5].spent").value(0))
                .andExpect(jsonPath("$.categories").isEmpty());
        get(ben, "/api/analytics?month=garbage").andExpect(status().isBadRequest());
    }

    @Test
    void reportShowsRenamedGroupsAndNewCurrenciesRightAway() throws Exception {
        TestUser asha = register("Asha");
        String groupId = createGroup(asha);
        addExpense(asha, groupId, equalExpense("Dinner", "100", asha, asha));
        String path = "/api/analytics?month=" + YearMonth.from(LocalDate.now());
        get(asha, path).andExpect(jsonPath("$.groups[0].name").value("Goa Trip"));

        put(asha, "/api/groups/" + groupId, """
                {"name": "Kerala Trip"}""").andExpect(status().isOk());
        post(asha, "/api/groups", """
                {"name": "New York", "currency": "USD"}""").andExpect(status().isCreated());

        get(asha, path)
                .andExpect(jsonPath("$.groups[0].name").value("Kerala Trip"))
                .andExpect(jsonPath("$.currencies.length()").value(2));
    }
}
