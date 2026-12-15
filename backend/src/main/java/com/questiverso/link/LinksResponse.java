package com.questiverso.link;

import java.util.List;

record LinksResponse(List<LinkResponse> outgoing, List<LinkResponse> incoming) {
}
