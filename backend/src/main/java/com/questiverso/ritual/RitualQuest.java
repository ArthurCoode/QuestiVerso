package com.questiverso.ritual;

import java.util.UUID;

import com.questiverso.user.AuthorResponse;

record RitualQuest(UUID id, String title, String type, AuthorResponse author, long answers, long thinks) {
}
