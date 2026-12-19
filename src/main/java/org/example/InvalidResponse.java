package org.example;

import java.io.IOException;

/** Nur feste Diagnosehinweise verwenden. Rohe API-Antworten können private Daten enthalten. */
final class InvalidResponse extends IOException {
    InvalidResponse(String hint) {
        super(hint);
    }
}
