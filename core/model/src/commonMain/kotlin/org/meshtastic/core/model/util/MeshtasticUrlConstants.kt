/*
 * Copyright (c) 2025-2026 Meshtastic LLC
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package org.meshtastic.core.model.util

/** Upstream Meshtastic's domain -- still ACCEPTED when a link is opened (MESHURL-2026-12-28; Robert question B). */
const val MESHTASTIC_HOST = "meshtastic.org"

/** MESHURL-2026-12-28: every link this app CREATES uses our own domain (Meshtastic's request, 12-28). */
const val GROUPTRACK_HOST = "grouptrack.org"

/** True for a host whose /e/ and /v/ links this app opens: ours, and upstream Meshtastic's until Robert answers question B. */
fun isShareHost(host: String?): Boolean {
    val h = host?.lowercase() ?: return false
    return h == GROUPTRACK_HOST || h == "www.$GROUPTRACK_HOST" || h == MESHTASTIC_HOST || h == "www.$MESHTASTIC_HOST"
}

/** Path segment for Shared Contact URIs. */
const val CONTACT_SHARE_PATH = "/v/"

/** Full prefix for Shared Contact URIs: https://grouptrack.org/v/# */
const val CONTACT_URL_PREFIX = "https://$GROUPTRACK_HOST$CONTACT_SHARE_PATH#"

/** Path segment for Channel Set URIs. */
const val CHANNEL_SHARE_PATH = "/e/"

/** Full prefix for Channel Set URIs: https://grouptrack.org/e/ */
const val CHANNEL_URL_PREFIX = "https://$GROUPTRACK_HOST$CHANNEL_SHARE_PATH"
