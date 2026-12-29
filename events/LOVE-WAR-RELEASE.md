# Love & War — cinematic takeover v5

Replica only: `dekhopur-staging`. Current staging version `8e033a5f-21b7-43f2-8db1-b1eba56b94ae`. Rollback to previous event preview: `a1254733-32af-4730-9445-d9fda7533cbb`. Production version remained `0d4cdc01-32ac-4359-8f86-7210077dfba3`.

Source: `love-war-event.html` plus `love-war-art.json` (original generated palace artwork; desktop WebP ~89 KiB, mobile ~38 KiB). Serve those base64 WebP bytes at `/__dp-love-war/v2/palace.webp` and `/__dp-love-war/v2/palace-small.webp` through an early GET/HEAD Worker route before authentication/database handlers, immutable cache, `image/webp` content type. No D1, KV or external services are needed for event effects or preference storage.

The theme includes a royal logo treatment, full-bleed palace artwork, curtain reveal (skippable, automatic once per browser session on homepage), crimson and gold effects, motion-respecting rose petals, gold embers, navigation toggle, short catalogue ribbons and themed tab backgrounds. Toggle persists locally. Player routes and Android TV are excluded. Production unchanged. Original art is not an official film poster.

Verified desktop public landing at 1348px and mobile public landing within 390px and 320px frames. Actual banner width matched viewport without horizontal overflow. Artwork loaded, toggle and reveal controls worked; logo treatment verified. Temporary test route removed. Signed-in mobile overlap was corrected in v3: toggle now mounts inside the application header, event banner mounts inside main, original hero no longer overlaps it, and the event preference starts fresh. Tested with the deployed authenticated-shell CSS and synthetic account controls at 390px and 320px, including artwork, toggle, reveal and no horizontal overflow. Actual authenticated catalogue and playback end-to-end regression verification is pending.

## January 2, 2027 launch checklist (IST)

- Obtain explicit approval for production launch; there is no scheduled production deployment.
- Download current production Worker (do not promote the entire staging Worker). Replace only its active seasonal markup injection with `love-war-event.html`; add the early asset handler above. Keep existing authentication, catalogue and player behavior, bindings, storage and deployment configuration unchanged.
- Verify authorized signed-in home/browse/continue/title, desktop/mobile navigation, toggle, reduced motion, playback route exclusions, production version and rollback. Do not add D1 queries. Deploy only after approval.

## V4 enhancements

The standard featured-title carousel is hidden only while the event's home banner is visible. Local countdown targets 00:00 IST on January 21 for the advertised theatrical release date, and 00:00 IST January 2 for the Dekhopur event launch. Countdown pauses on hidden pages and when switched off; no API requests. Cast cards link to the published first-look posters for Ranbir Kapoor, Alia Bhatt and Vicky Kaushal; the film trailer links to the producer's official YouTube upload, with no rehosted images or video. Verified countdown ticking and cast links appearing on the public landing and disappearing when toggled off; signed-in session verification pending.

## V5 catalogue polish

Gold ornaments on actual catalogue headings, romance/action rail accents (where existing rails are present), subtle poster hover, one-shot emblem glint, rose/gold burst during the existing reveal, and 230ms event-scoped native view transition styling. All respect reduced motion. Full-bleed mobile catalogue rails use measured viewport width in event mode. Synthetic signed-in-shell fixtures at 390px and 320px verified headings, 16 reveal particles, original carousel hidden and no horizontal overflow. Temporary fixture removed. Native cross-document animation on authenticated navigation remains to be verified.
