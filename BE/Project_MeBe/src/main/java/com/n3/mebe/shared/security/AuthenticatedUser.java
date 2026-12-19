package com.n3.mebe.shared.security;

import java.io.Serializable;

/** Principal đặt vào SecurityContext sau khi xác thực JWT. */
public record AuthenticatedUser(int userId, String username) implements Serializable {
}
