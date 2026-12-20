package com.questiverso.moderation;

import com.questiverso.user.AuthorResponse;

record TeamMember(AuthorResponse person, String role) {
}
