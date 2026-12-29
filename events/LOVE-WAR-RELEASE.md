# Love & War seasonal event

Preview Worker: `dekhopur-staging`. Production Worker: `dekhopur` (not deployed in this change).

Source: `love-war-event.html`. Original CSS-only artwork; no promotional film image is bundled. Theme starts enabled on staging, and the local toggle stores its preference in localStorage. It uses no D1, KV or remote event APIs. The banner is home-only; theme controls are scoped to home, browse, continue, my-list, and title pages, excluding TV user agents and `tv=1`. CSS motion pauses when the banner is outside the viewport or the document is hidden; reduced-motion removes the particles.

Staging deployment: `a1254733-32af-4730-9445-d9fda7533cbb`. Pre-event rollback version: `e9765b0c-d428-4650-a5d2-188f14690cd4`.

Public home checked in desktop at 1348 CSS pixels, and inside 390px and 320px mobile test frames using the public landing markup. The banner width matched the viewport and the document had no horizontal overflow; toggling on/off worked. The temporary layout test route was removed. Authenticated catalogue and player flows were not exercised in this verification.

## January 2, 2027 (IST) release

1. Obtain explicit approval for production deployment. Do not simply replace the production Worker with the staging Worker.
2. Retrieve the **current production** Worker and identify the existing seasonal event injection. Make the smallest targeted replacement with the markup from this branch. Keep title/player navigation, authentication, bindings, database and cache behavior intact. Disable the legacy event injection only, not other application logic.
3. Verify syntax, desktop/mobile layout, reduced motion, toggle persistence and authenticated browsing in a controlled authorized session. Check production and staging settings before/after.
4. Deploy only after approval, verify current production deployment, and retain the preceding production version for rollback.

The event label changes on January 2 at 00:00 IST. No automatic production deployment has been configured.