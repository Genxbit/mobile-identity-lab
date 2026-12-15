# Phase 3 Android demo design

The demo follows one identity card from signed out, through simulated sign-in, to a protected profile. Home introduces that journey. Explore gives each learning scenario its own screen. Session shows the current state and what the visitor can do next. Developer tools are available from the top app bar.

## Mockups

| Board | Screens |
|---|---|
| [Sign-in journey](mockups/sign-in-journey.png) | Home, method chooser, email sign-in, signed-in result |
| [Sign-in states](mockups/sign-in-states.png) | Create a demo account, loading, connection error, MFA |
| [Destinations](mockups/destinations.png) | Protected profile, Explore overview, Session overview, Developer tools |
| [Explore journeys](mockups/explore-journeys.png) | Explore with all five scenarios, passkey setup, MFA setup, recovery start |
| [Email and Age Signals](mockups/explore-email-and-age-signals.png) | Verify or change email, request an email change, try a sample age signal |
| [Scenario follow-up](mockups/scenario-follow-up.png) | Passkey setup success, recovery code, email change confirmation, revoked session |
| [Session actions](mockups/session-actions.png) | Signed out, active session, expanded experiments, early expiry concept |
| [Session states](mockups/session-states.png) | Final expiry action, pending verification, refresh failure |

## Artwork

- [Locked identity card](artwork/identity-card-locked.png)
- [Signed-in identity card](artwork/identity-card-signed-in.png)
- [Icon sheet](artwork/icon-sheet.png)

The icon sheet reads left to right. Row one is Home, Explore, Session, and Developer tools. Row two is email, passkey, MFA, and recovery. Row three is email verification, age signals, refresh, and activity log.

## Decisions for implementation

The sign-in journey board is the visual reference for the Home, method chooser, email sign-in, and signed-in screens. The email screen keeps the same fields and appearance for both actions: **Sign in** submits a login, while **Create test account** submits registration using those fields. The Developer tools screen follows the destination board: backend connection, feature status, event log, and reset. MFA is enabled from **Protect an account**; Google nonce validation appears only in the Google sign-in flow.

- Use the first storyboard's abstract portrait across the journey. Use warm ivory `#F7F5EF`, ink navy `#101B3A`, cobalt `#284CD5`, and pale mint `#D6F1DF` for success. Render labels and controls natively in Compose.
- Follow the five-scenario Explore board. Keep the bottom bar on Home, Explore, and Session. Each focused journey uses Back to return to its starting screen.
- Use sample addresses under `example.test` in the app and previews.
- Offer **Continue verification** while MFA is pending. Reveal protected profile data after the protected profile request succeeds. Passkey setup and account recovery each lead to a separate sign-in step.
- Keep each Explore destination on its own focused screen. Use the same card, icon tile, input, and primary action patterns across passkey setup, MFA, recovery, email management, and age signals.
- Follow the **Session actions** and **Session states** boards for signed-out, active, expired, revoked, and MFA-pending states. Offer refresh where applicable and keep **Sign in again** available because the current stub rejects refresh once inactive. Keep refresh strategy, rotation, storage, forced expiry and revocation, and local credential clearing under **Session experiments**.
- Keep simulated outcomes visible. Age Signals uses a neutral icon and reports that no age decision was made. Technical details and sanitized events can appear under **How this worked** or in Developer tools.
- Use standard Material controls, text and icons together for status, and 48 dp minimum touch targets. Plan Compose previews for compact screens, large text, loading, connection failure, and MFA. With reduced motion, show the card state change immediately.

The PNGs are design references. The [roadmap](../../ROADMAP.md) defines Phase 3 scope.
