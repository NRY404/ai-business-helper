package com.ainxy.aibusinesshelper.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class SensitiveDataDesensitizer {

    private static final Pattern ID_CARD_PATTERN = Pattern.compile("([1-9]\\d{5})(\\d{8})(\\d{3}[\\dXx])");
    private static final Pattern PHONE_PATTERN = Pattern.compile("(1[3-9]\\d)(\\d{4})(\\d{4})");
    private static final Pattern BANK_CARD_PATTERN = Pattern.compile("(\\d{4})(\\d{8,12})(\\d{4})");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("([a-zA-Z0-9._%+-]+)@([a-zA-Z0-9.-]+)\\.([a-zA-Z]{2,})");
    private static final Pattern ADDRESS_PATTERN = Pattern.compile("([省市县])([^省市县]+?)(街道|路|巷|弄|号)");

    public String desensitize(String content) {
        if (content == null || content.isEmpty()) {
            return content;
        }

        String result = content;
        
        result = maskIdCard(result);
        result = maskPhone(result);
        result = maskBankCard(result);
        result = maskEmail(result);
        
        log.debug("Sensitive data desensitized: content length before={}, after={}", content.length(), result.length());
        
        return result;
    }

    private String maskIdCard(String content) {
        Matcher matcher = ID_CARD_PATTERN.matcher(content);
        return matcher.replaceAll("$1********$3");
    }

    private String maskPhone(String content) {
        Matcher matcher = PHONE_PATTERN.matcher(content);
        return matcher.replaceAll("$1****$3");
    }

    private String maskBankCard(String content) {
        Matcher matcher = BANK_CARD_PATTERN.matcher(content);
        return matcher.replaceAll("$1********$3");
    }

    private String maskEmail(String content) {
        Matcher matcher = EMAIL_PATTERN.matcher(content);
        return matcher.replaceAll(match -> {
            String username = match.group(1);
            if (username.length() <= 2) {
                return match.group(1) + "***@" + match.group(2) + "." + match.group(3);
            }
            return username.charAt(0) + "***" + username.charAt(username.length() - 1) + 
                   "@" + match.group(2) + "." + match.group(3);
        });
    }

    public boolean containsSensitiveData(String content) {
        if (content == null || content.isEmpty()) {
            return false;
        }
        
        return ID_CARD_PATTERN.matcher(content).find()
                || PHONE_PATTERN.matcher(content).find()
                || BANK_CARD_PATTERN.matcher(content).find()
                || EMAIL_PATTERN.matcher(content).find();
    }
}