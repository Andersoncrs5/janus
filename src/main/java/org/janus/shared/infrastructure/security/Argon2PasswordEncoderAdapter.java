package org.janus.shared.infrastructure.security;

import de.mkammerer.argon2.Argon2;
import de.mkammerer.argon2.Argon2Factory;
import jakarta.enterprise.context.ApplicationScoped;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.properties.Argon2Properties;
import org.janus.shared.infrastructure.resilience.Bulkhead;

@ApplicationScoped
public class Argon2PasswordEncoderAdapter implements PasswordEncoderPort {

    private final Argon2Properties properties;
    private final Bulkhead bulkhead;
    private final Argon2 argon2 = Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id);

    public Argon2PasswordEncoderAdapter(Argon2Properties properties) {
        this.properties = properties;
        this.bulkhead = new Bulkhead(
                properties.atOnce().orElseGet(() -> Runtime.getRuntime().availableProcessors()), properties.patience());
    }

    @Override
    public String encode(String password) {
        return bulkhead.run(() -> argon2.hash(
                properties.iterations(), properties.memoryKb(), properties.parallelism(), password.toCharArray()));
    }

    @Override
    public boolean matches(String password, String hash) {
        return bulkhead.run(() -> argon2.verify(hash, password.toCharArray()));
    }

    @Override
    public boolean isOutdated(String hash) {
        return argon2.needsRehash(
                hash, properties.iterations(), properties.memoryKb(), properties.parallelism());
    }
}
