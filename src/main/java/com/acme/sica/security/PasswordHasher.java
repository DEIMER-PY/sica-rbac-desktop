package com.acme.sica.security;

import org.mindrot.jbcrypt.BCrypt;

/** Hash de contraseñas con BCrypt (salt aleatorio + factor de costo). */
public final class PasswordHasher {

    private static final int COST = 10;

    private PasswordHasher() {
    }

    public static String hash(String plain) {
        return BCrypt.hashpw(plain, BCrypt.gensalt(COST));
    }

    public static boolean matches(String plain, String hash) {
        if (plain == null || hash == null || !hash.startsWith("$2")) {
            return false;
        }
        return BCrypt.checkpw(plain, hash);
    }
}
