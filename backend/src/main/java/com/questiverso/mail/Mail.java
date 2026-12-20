package com.questiverso.mail;

public record Mail(String to, String subject, String text, String html) {
}
