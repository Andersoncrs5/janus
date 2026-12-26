package org.janus.modules.audit.domain.chain;

public record SignedPlace(ChainPlace place, String signature) {
}
