package com.splitwisepro.analytics;

import java.time.YearMonth;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.splitwisepro.common.ApiException;
import com.splitwisepro.common.CurrentUserId;

@RestController
public class AnalyticsController {

    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/api/analytics")
    SpendingReport report(@CurrentUserId UUID userId, @RequestParam YearMonth month,
            @RequestParam(required = false) String currency) {
        if (month.getYear() < 2000 || month.getYear() > 2100) {
            throw ApiException.badRequest("Choose a month between 2000 and 2100.");
        }
        return analytics.report(userId, currency, month);
    }
}
