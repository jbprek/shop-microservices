package com.example.platform.security;

import java.util.Set;

/**
 * The shop's roles (docs/adr/0023). Keycloak issues them as lower-case realm roles; Spring sees them as
 * {@code ROLE_<NAME>}. The hierarchy lives in {@link ShopSecurityAutoConfiguration#roleHierarchy()}:
 * SUPERUSER &gt; MANAGER &gt; CLERK, and SUPERUSER &gt; USER.
 */
public final class Roles {

	/** A customer: places orders and sees only their own. */
	public static final String USER = "USER";

	/** Staff: maintains the catalog and stock. */
	public static final String CLERK = "CLERK";

	/** A clerk who also sees and manages every customer's orders. */
	public static final String MANAGER = "MANAGER";

	/** Everything, including the CSV imports. */
	public static final String SUPERUSER = "SUPERUSER";

	static final Set<String> ALL = Set.of(USER, CLERK, MANAGER, SUPERUSER);

	private Roles() {}
}
