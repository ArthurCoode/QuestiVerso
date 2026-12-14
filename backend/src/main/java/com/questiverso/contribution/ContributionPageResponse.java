package com.questiverso.contribution;

import java.util.List;

record ContributionPageResponse(List<ContributionResponse> items, ContributionCursor nextCursor) {
}
