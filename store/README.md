# Publishing the 2.0 beta

Everything in this folder is ready to upload. Listing text and form answers are in [listing.md](listing.md).

| File | Use |
|---|---|
| `icon-512.png` | Store icon (512 × 512, 32-bit PNG) |
| `feature-graphic.png` | Feature graphic (1024 × 500) |
| `screenshots/01-…07-….png` | Phone screenshots (1080 × 1920), in suggested order |
| `src/*.svg` | Sources for the icon and feature graphic (`rsvg-convert` renders them) |
| `../docs/privacy-policy.html` | Privacy policy, to be served by GitHub Pages |

## 1. Build the bundle

```bash
./gradlew :app:bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab`, signed with the original 2011 key from `keystore.properties`
(SHA-256 `FB:11:E4:F6:…:77:EB:AA`). To try the shrunk release build on a device first, alongside the debug app:

```bash
./gradlew :app:installReleaseTest
```

Bump `versionCode` (and `versionName`) in `app/build.gradle.kts` for every upload. Play rejects a versionCode it has seen before.

## 2. Publish the privacy policy

Push `docs/` to GitHub, then in the repository's **Settings → Pages**, set the source to the `docs` folder on your branch.
The policy will be at `https://murrant.github.io/ScoreKeep/privacy-policy.html`.

## 3. Play Console

1. Sign in and confirm the developer account and the Score Keep app are still there and active.
2. **App signing (Setup → App signing):** check which key Play expects.
   - "Upload key" = the 2011 key: the bundle uploads as-is.
   - Not enrolled in Play App Signing: Play will ask you to enroll on first bundle upload. Choose to use your existing app signing key (export it with Google's PEPK tool when prompted).
3. **Store presence → Main store listing:** paste the text from `listing.md`; upload the icon, feature graphic and screenshots.
4. **Policy → App content:** fill in the forms using the answers in `listing.md`:
   - Privacy policy URL
   - Data safety ("no data collected")
   - Content rating questionnaire
   - Target audience
   - Ads ("no")
   - App access ("all functionality available")
5. **Testing → Internal testing** (fastest, up to 100 testers) or **Closed testing**:
   - Create a release, upload `app-release.aab`, and paste the release notes from `listing.md`.
   - Add testers by email list or Google Group, then roll out.
6. Share the opt-in link from the testing track with your testers.

Old beta testers get 2.0 as an update. Their old games aren't carried over; the release notes say so.
