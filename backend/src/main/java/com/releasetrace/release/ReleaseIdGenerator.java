package com.releasetrace.release;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public final class ReleaseIdGenerator {
    private static final String CROCKFORD_BASE32 = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private static final int SUFFIX_LENGTH = 12;

    private final SecureRandom secureRandom;

    public ReleaseIdGenerator() {
        this(new SecureRandom());
    }

    ReleaseIdGenerator(SecureRandom secureRandom) {
        this.secureRandom = secureRandom;
    }

    public String generate() {
        StringBuilder id = new StringBuilder("RLX-");
        for (int index = 0; index < SUFFIX_LENGTH; index++) {
            id.append(CROCKFORD_BASE32.charAt(secureRandom.nextInt(CROCKFORD_BASE32.length())));
        }
        return id.toString();
    }
}
