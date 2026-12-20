package com.questiverso.ritual;

import java.time.LocalDate;

record PlannedDay(LocalDate day, RitualQuest quest, boolean chosen) {
}
