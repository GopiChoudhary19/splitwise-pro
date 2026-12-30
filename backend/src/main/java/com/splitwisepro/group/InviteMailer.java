package com.splitwisepro.group;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** Emails people about an invite. It reads the same whether or not they already have an account. */
@Component
public class InviteMailer {

    public record Invitation(String to, String invitedBy, String groupName) {
    }

    private static final Logger log = LoggerFactory.getLogger(InviteMailer.class);
    /** Keeps an account from being used to flood strangers with email. */
    static final int MAX_PER_HOUR = 20;

    private final JavaMailSender mail;
    private final StringRedisTemplate redis;
    private final String from;
    private final String appUrl;

    public InviteMailer(JavaMailSender mail, StringRedisTemplate redis, @Value("${app.mail.from}") String from,
            @Value("${app.url}") String appUrl) {
        this.mail = mail;
        this.redis = redis;
        this.from = from;
        this.appUrl = appUrl;
    }

    /** Returns whether the mail server accepted the email. A failure is logged, never thrown. */
    public boolean send(UUID senderId, Invitation invitation) {
        if (!withinLimit(senderId)) {
            log.warn("User {} reached the limit of {} invite emails per hour", senderId, MAX_PER_HOUR);
            return false;
        }
        try {
            mail.send(compose(invitation));
            return true;
        } catch (MailException | MessagingException e) {
            log.error("Could not send an invite email: {}", e.getMessage());
            return false;
        }
    }

    private MimeMessage compose(Invitation invitation) throws MessagingException {
        String invitedBy = singleLine(invitation.invitedBy());
        String groupName = singleLine(invitation.groupName());
        String text = """
                %s invited you to join "%s" on SplitWise Pro, where groups share expenses.

                To join, sign in or create an account with this email address (%s):
                %s/groups

                If you don't know this person, you can ignore this email.
                """.formatted(invitedBy, groupName, invitation.to(), appUrl);
        String html = """
                <div style="font-family:sans-serif;font-size:16px;line-height:1.5;color:#17201c">
                <p><strong>%s</strong> invited you to join <strong>%s</strong> on SplitWise Pro, where groups share \
                expenses.</p>
                <p>To join, sign in or create an account with this email address (%s).</p>
                <p><a href="%s/groups" style="display:inline-block;padding:10px 18px;border-radius:8px;\
                background:#0f6b5c;color:#ffffff;text-decoration:none">Open SplitWise Pro</a></p>
                <p style="color:#58665f;font-size:14px">If you don't know this person, you can ignore this email.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(invitedBy), HtmlUtils.htmlEscape(groupName),
                HtmlUtils.htmlEscape(invitation.to()), HtmlUtils.htmlEscape(appUrl));

        MimeMessage message = mail.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
        helper.setFrom(from);
        helper.setTo(invitation.to());
        helper.setSubject("%s invited you to %s".formatted(invitedBy, groupName));
        helper.setText(text, html);
        return message;
    }

    private boolean withinLimit(UUID senderId) {
        String key = "invite-emails:" + senderId;
        // Create the counter with its expiry first, so a counter can never exist without one.
        redis.opsForValue().setIfAbsent(key, "0", Duration.ofHours(1));
        Long sent = redis.opsForValue().increment(key);
        return sent != null && sent <= MAX_PER_HOUR;
    }

    private static String singleLine(String text) {
        return text.replaceAll("\\p{Cntrl}+", " ");
    }
}
