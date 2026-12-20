package com.questiverso.ritual;

import java.time.LocalDate;

record DailyQuestion(LocalDate day, RitualQuest quest, boolean chosen) {
}
