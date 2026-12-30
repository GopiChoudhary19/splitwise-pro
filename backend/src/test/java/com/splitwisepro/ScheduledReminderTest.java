package com.splitwisepro;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.beans.factory.annotation.Autowired;

import com.splitwisepro.settlement.ReminderService;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/** Runs alone, because it notifies every debtor in the database, including those of other tests. */
@Isolated
class ScheduledReminderTest extends ApiTest {

    @Autowired
    private ReminderService reminders;

    @Test
    void weeklyRemindersGoToPeopleWhoOweMoney() throws Exception {
        TestUser asha = register("Asha");
        TestUser ben = register("Ben");
        addExpense(asha, createGroup(asha, ben), equalExpense("Dinner", "100", asha, asha, ben));
        reminders.sendScheduledReminders();
        reminders.sendScheduledReminders();
        get(ben, "/api/notifications")
                .andExpect(jsonPath("$.items[0].message").value("You still owe INR 50.00 in Goa Trip."))
                .andExpect(jsonPath("$.items[0].type").value("PAYMENT_REMINDER"))
                .andExpect(jsonPath("$.items[1].type").value("EXPENSE_ADDED"));
        get(asha, "/api/notifications").andExpect(jsonPath("$.items[?(@.type == 'PAYMENT_REMINDER')]").isEmpty());
    }
}
