# India Cyber Cafe — Global Design System
**Version:** 1.0  
**Source:** `indiacybercafecom/India-Cyber-Cafe` repository (`design.md`, `src/index.css`, `src/App.tsx`)  
**Purpose:** Shared visual specification for the India Cyber Cafe website and native Android Kotlin app.

> This document preserves the website's existing design tokens and component principles, and adds implementation guidance for translating them into Android views. Where a value is explicitly defined in the website source, it is treated as authoritative. Android-specific mappings are implementation guidance.

---

## 1. Product and Brand Direction

India Cyber Cafe is a trusted digital service counter for online applications, government forms, document services, printing, payments, and everyday cyber cafe tasks.

The interface must feel:
- **Trustworthy:** clear prices, visible status, secure handling of personal information.
- **Approachable:** plain language and friendly guidance for users with different levels of digital confidence.
- **Efficient:** users can find a service, understand the next step, and complete an action quickly.
- **Indian and civic-minded:** restrained saffron and navy brand signals with a modern neutral interface.

Do not make the product look like a government portal, banking dashboard, or festival landing page. Avoid decorative flag imagery and excessive tricolour accents.

### Brand personality
Confident, helpful, precise, respectful, and locally familiar.

### Voice and content
- Use short, direct sentences.
- Prefer familiar words: “Upload document” rather than “Provide documentation”.
- State costs and processing times before commitment.
- Explain errors with a clear next action.
- English is the primary interface language; keep layouts ready for Hindi and regional translations.
- Use sentence case for labels, buttons, and headings.

---

## 2. Color System

### 2.1 Brand colors

| Token | Hex | RGB | Usage |
|---|---|---|---|
| Brand Saffron | `#FF9933` | `255, 153, 51` | Primary actions, active highlights, progress |
| Brand Saffron Dark | `#E87516` | `232, 117, 22` | Hover and pressed primary actions |
| Brand Navy | `#000080` | `0, 0, 128` | Main headings, navigation, secondary actions |
| Brand Navy Light | `#4B6CB7` | `75, 108, 183` | Secondary navy surfaces, illustrations, selected accents |

### 2.2 Neutral / surface colors

| Token | Hex | RGB | Usage |
|---|---|---|---|
| Page Background | `#F8FAFC` | `248, 250, 252` | Global screen/page background |
| Card Surface | `#FFFFFF` | `255, 255, 255` | Cards, modals, forms, tables |
| Muted Surface | `#F1F5F9` | `241, 245, 249` | Input backgrounds, inactive areas, skeletons |
| Strong Text | `#0F172A` | `15, 23, 42` | Main body text and headings |
| Muted Text | `#475569` | `71, 85, 105` | Supporting copy and metadata |
| Border | `#E2E8F0` | `226, 232, 240` | Dividers, input and card borders |
| Strong Border | `#CBD5E1` | `203, 213, 225` | Stronger separators and focus-adjacent borders |

### 2.3 Status colors

| Status token | Foreground | Background | Usage |
|---|---|---|---|
| Success | `#15803D` | `#DCFCE7` | Completed, verified, available |
| Warning | `#B45309` | `#FEF3C7` | Pending, needs attention, expiring |
| Danger | `#B91C1C` | `#FEE2E2` | Failed, destructive, rejected |
| Info | `#0369A1` | `#E0F2FE` | Informational and processing states |

### 2.4 Color rules
1. Use saffron for the primary action in a workflow whenever possible.
2. Use navy for navigation, headings, and secondary actions—not every surface.
3. Use `#0F172A` or `#475569` for text; never use saffron or navy-light for long paragraphs.
4. Never communicate a status by color alone. Include a text label and/or icon.
5. Meet WCAG AA contrast: 4.5:1 for normal text and 3:1 for large text and UI boundaries.
6. On saffron, use dark navy/strong text when contrast permits; avoid small white text on bright saffron.

---

## 3. Typography

### Website font
- Primary: **Poppins**
- Fallback: `ui-sans-serif, system-ui, sans-serif`

### Type scale (website reference)

| Style | Size / Line height | Weight | Usage |
|---|---:|---:|---|
| Display | 40px / 48px | 700–800 | Home headline only |
| Page heading | 32px / 40px | 700 | Main page title |
| Section heading | 24px / 32px | 600–700 | Sections and modal titles |
| Card heading | 18px / 28px | 600 | Service, product, order titles |
| Body | 16px / 24px | 400 | Default reading text |
| Body small | 14px / 20px | 400–500 | Supporting copy and table content |
| Caption | 12px / 16px | 500–600 | Metadata, labels, timestamps |
| Button | 14px / 20px | 600–700 | Actions and controls |

- Letter spacing: `0`.
- Use sentence case.
- Use uppercase only for compact status badges or short metadata.
- On wide layouts, keep text blocks around 60–75 characters per line.

### Android typography mapping
Use Poppins where bundled/licensed and available offline; otherwise use a consistent sans-serif fallback. Android text sizes below are **sp**, not px.

| Role | Android size | Weight |
|---|---:|---|
| Display | 32sp | Bold / ExtraBold |
| Page title | 26sp | Bold |
| Section title | 20sp | SemiBold / Bold |
| Card title | 16sp | SemiBold |
| Body | 14sp–16sp | Normal |
| Supporting | 13sp–14sp | Normal / Medium |
| Caption | 11sp–12sp | Medium |
| Button | 14sp | SemiBold |

Respect Android font scaling and avoid fixed-height text containers that clip enlarged text.

---

## 4. Layout and Spacing

### Website layout
- Maximum content width: `1200px`.
- Horizontal gutter: `16px` mobile, `24px` tablet, `32px` desktop.
- Use full-width section bands with a constrained inner container.
- Keep the primary action close to the content it affects.

### Spacing scale
Use a 4px base unit:

`4, 8, 12, 16, 20, 24, 32, 40, 48, 64, 80px`

Common usage:
- Related controls: `8px`.
- Form-field vertical gap: `16px`.
- Card padding: `16px` mobile, `24px` desktop.
- Section separation: `48px` mobile, `64px` desktop.

### Android spacing
Translate the same values to `dp`:
`4, 8, 12, 16, 20, 24, 32, 40, 48, 64, 80dp`.

Use `16dp` screen gutters as the default mobile baseline. Maintain at least `48dp × 48dp` touch targets for Android interactive controls (the website design system specifies a minimum 44px × 44px).

---

## 5. Shape, Radius, Borders, and Elevation

### Radius tokens (website source)
| Element | Radius |
|---|---:|
| Small controls and inputs | `12px` |
| Cards and panels | `16px` |
| Large feature surfaces and modals | `24px` |
| Pills | Fully rounded; only for statuses, filters, and compact tags |

Android equivalent: use the same numeric values as `dp`.

### Borders
- Standard border: `1px solid #E2E8F0`.
- Strong border: `1px solid #CBD5E1`.
- Navy outline action: `1px solid #000080`.

### Shadows (website source)
```css
--shadow-sm: 0 1px 2px rgb(15 23 42 / 0.06);
--shadow-md: 0 8px 24px rgb(15 23 42 / 0.10);
--shadow-lg: 0 16px 40px rgb(15 23 42 / 0.14);
```

Android elevation guidance:
- Small card: `2dp`.
- Raised card / menu: `4dp–8dp`.
- Dialog: platform dialog elevation.
Use borders for structure and shadows for hierarchy. Do not overuse elevation.

Avoid excessive rounded containers and avoid nesting cards unless the inner card is a clearly separate repeated item.

---

## 6. Buttons

### Primary button
- Background: `#FF9933`.
- Text: `#000080` (strong contrast).
- Font: `14px`, weight `600–700`.
- Website component: `min-height: 44px`, horizontal padding `20px` (small screens may use `24px`), vertical padding `10px`.
- Radius: `12px`.
- Shadow: small (`0 1px 2px rgb(15 23 42 / 0.06)`).
- Hover: `#E87516`.
- Pressed: subtle scale `0.98`.
- Disabled: opacity `50%`, not-allowed cursor.
- Include icon only when it improves scanning; keep text for important actions.

### Secondary outline button (website component)
- Background: `#FFFFFF`.
- Border: `1px solid #000080`.
- Text: `#000080`.
- Font: `14px`, weight `600`.
- Radius: `12px`.
- Minimum height: `44px`.
- Horizontal padding: `20px`.
- Hover: navy background `#000080`, white text.
- Pressed: scale `0.98`.
- Disabled: opacity `50%`.

### Login button — screenshot-specific compact variant
Use this compact variant only where the header Login control needs to match the supplied screenshot:
- Width: `80px`.
- Height: `40px`.
- Padding: `0`.
- Background: `#FFFFFF`.
- Border: `1px solid #17165C`.
- Radius: `14px`.
- Text: `#17165C`.
- Font size: `14px`.
- Font weight: `600`.
- Hover background: `#F1F5F9`.
- Transition: `200ms`.
- Preserve existing login action and accessibility focus state.

### Button hierarchy
- Primary: saffron filled, one dominant action per major workflow.
- Secondary: navy outline or navy text on neutral surface.
- Tertiary: text-only, low-priority actions.
- Destructive: danger red; irreversible actions require confirmation.
- Define default, hover, focus, pressed, disabled, and loading states.

---

## 7. Cards and Panels

### Standard card
- Background: `#FFFFFF`.
- Border: `1px solid #E2E8F0`.
- Radius: `16px`.
- Padding: `16px` mobile / `24px` desktop.
- Website shadow: small (`0 1px 2px rgb(15 23 42 / 0.06)`).
- Hover border: `#CBD5E1`.
- Layout: vertical flex; website default card text alignment is centered where appropriate.
- Content: clear title, concise supporting information, and one obvious next action.

Use cards for:
- Services
- Products
- Documents
- Orders
- Reviews
- Summary metrics where appropriate

Do not fill cards with decorative copy. Avoid nesting cards unnecessarily.

### Android card
Use a white Material/Card container with:
- `16dp` corner radius.
- `1dp` border in `#E2E8F0`.
- `16dp` internal padding (or `20dp` for spacious feature cards).
- `2dp` elevation maximum for standard cards.
- `8dp–12dp` gap between related cards.

---

## 8. Inputs and Forms

### Input field (website source)
- Minimum height: `44px`.
- Width: `100%`.
- Radius: `12px`.
- Border: `1px solid #E2E8F0`.
- Background: `#FFFFFF`.
- Text: `#0F172A`.
- Horizontal padding: `16px`.
- Vertical padding: `10px`.
- Font: `14px`; `16px` at larger breakpoints.
- Placeholder: muted slate (`#94A3B8`-like neutral).
- Hover border: `#CBD5E1`.
- Focus border: `#000080`.
- Focus ring: 2px navy at approximately 15% opacity.

### Form rules
- Give every field a visible label.
- Show required state before submission.
- Use helper text for format, file size, and privacy requirements.
- Place validation beside the relevant field.
- Preserve entered values after validation errors.
- Review details and totals before payment/final submission.

### Android form guidance
- Use outlined text fields or equivalent native controls.
- Keep labels visible; do not rely only on placeholder text.
- Use at least `48dp` control height.
- Show inline errors and helper text.
- Ensure keyboard type matches the field (phone, email, numeric, etc.).
- Maintain clear enabled, focused, error, and disabled states.

---

## 9. Badges and Status

Use compact pill-shaped badges only for statuses, filters, and small tags.

| State | Text color | Background |
|---|---|---|
| Success | `#15803D` | `#DCFCE7` |
| Warning | `#B45309` | `#FEF3C7` |
| Danger | `#B91C1C` | `#FEE2E2` |
| Info | `#0369A1` | `#E0F2FE` |

- Include explicit text: `Pending`, `Completed`, `Rejected`, `Needs review`, etc.
- Do not use color as the only status indicator.
- Use compact padding; avoid large attention-grabbing badges.

---

## 10. Navigation

### Website navbar
- White background.
- Thin bottom border.
- Wordmark on the left.
- Primary navigation in the middle.
- Account and primary action on the right.
- Mobile navigation collapses into a menu.
- Active route: navy text plus a saffron indicator.

### Android app navigation
For a native app, use a standard bottom navigation bar when there are 3–5 top-level destinations:
- White surface.
- Top divider `#E2E8F0`.
- Active icon/label: brand navy or saffron accent according to the screen's hierarchy.
- Inactive icon/label: `#475569`.
- Keep labels short and visible.
- Respect system navigation insets and gesture navigation.
Do not reproduce a desktop navbar literally on a phone.

---

## 11. Modals, Dialogs, Drawers, and Sheets

Use a modal/dialog for:
- Authentication
- Focused confirmation
- Payment confirmation
- Document preview

Use a drawer or bottom sheet for:
- Filters
- Contextual details
- Secondary actions on mobile

Rules:
- Clear title and close control.
- Manage focus correctly.
- Provide a back/escape path.
- Destructive confirmations must state exactly what will happen.
- On Android, use native Dialog / BottomSheet patterns and handle system Back.

---

## 12. Page and Screen Patterns

### Home
- Show service search or primary service categories immediately.
- Follow with popular services.
- Include a simple “How it works” sequence.
- Provide trust signals and an easy contact/help route.

### Service listing and detail
- Category filters and search.
- Service cards.
- Transparent price.
- Expected turnaround.
- Required documents.
- Strong “Start application” action.

### Store and product detail
- Product image, title, price, availability.
- Delivery or pickup information.
- Quantity control and checkout action.
- Do not bury purchase controls.

### Apply and checkout
Use a clear step sequence:
`Details → Documents → Review → Payment → Confirmation`

- Keep entered data recoverable.
- Summarize total charges before payment.
- Make payment state clear.

### Track and profile
Prioritize:
- Current status.
- Reference number.
- Next required action.
- Support contact.
Use a timeline for application progress.

### Admin and operator
- Dense, scannable layouts.
- Summary metrics, filters, tables, status badges.
- Clearly separated approval/management actions.
- Avoid marketing-style hero sections.

### Android adaptation
Preserve the same content hierarchy and visual language, but redesign layouts for touch, narrow widths, system bars, and Android navigation. Do not force desktop grids or tables into a phone screen.

---

## 13. Icons and Imagery

- Use one consistent icon family and stroke weight.
- Website icon sizes: `16px` inline, `20px` controls, `24px` feature icons.
- Pair unfamiliar icons with a tooltip or visible label.
- Prefer real service-related imagery and document/product previews.
- Keep imagery bright, legible, and relevant.
- Do not use blurred stock photos where users need to inspect an object or document.
- Provide alt text for meaningful images; mark decorative images as decorative.

Android equivalents: `16dp`, `20dp`, and `24dp`. Use vector drawables or a consistent icon library; avoid mixing filled and outlined styles randomly.

---

## 14. Motion and Interaction

- Hover/focus/color transitions: `150–200ms`.
- Modal and section entrances: `250–350ms`.
- Prefer opacity and small vertical translation over large movement.
- Provide reduced-motion behavior.
- Loading states must preserve layout dimensions.
- Never use motion as the only success/failure signal.
- Android should use restrained state transitions and respect system animator settings.

---

## 15. Accessibility, Privacy, and Trust

- Use semantic heading order and navigation landmarks on web.
- Every interactive element must be keyboard reachable with visible focus.
- Dialogs must manage focus and return it to the trigger on close.
- Support zoom to 200% without loss of content or functionality.
- Never expose personal documents, payment details, or application data in decorative previews or URLs.
- Confirm privacy-sensitive uploads and explain retention/use where relevant.
- Maintain sufficient contrast and readable text scaling.
- Android: provide content descriptions for meaningful icons, logical TalkBack order, large touch targets, and support system font scaling.

---

## 16. Android Kotlin Theme Tokens

Use these as the shared source of truth in the Kotlin app.

### Kotlin color constants
```kotlin
import androidx.compose.ui.graphics.Color

object IccColors {
    val BrandSaffron = Color(0xFFFF9933)
    val BrandSaffronDark = Color(0xFFE87516)
    val BrandNavy = Color(0xFF000080)
    val BrandNavyLight = Color(0xFF4B6CB7)

    val PageBackground = Color(0xFFF8FAFC)
    val CardBackground = Color(0xFFFFFFFF)
    val MutedBackground = Color(0xFFF1F5F9)

    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)

    val Border = Color(0xFFE2E8F0)
    val BorderStrong = Color(0xFFCBD5E1)

    val Success = Color(0xFF15803D)
    val SuccessBackground = Color(0xFFDCFCE7)
    val Warning = Color(0xFFB45309)
    val WarningBackground = Color(0xFFFEF3C7)
    val Danger = Color(0xFFB91C1C)
    val DangerBackground = Color(0xFFFEE2E2)
    val Info = Color(0xFF0369A1)
    val InfoBackground = Color(0xFFE0F2FE)
}
```

### Compose shape tokens
```kotlin
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object IccShapes {
    val Control = RoundedCornerShape(12.dp)
    val Card = RoundedCornerShape(16.dp)
    val LargeSurface = RoundedCornerShape(24.dp)
    val LoginButton = RoundedCornerShape(14.dp)
    val Pill = RoundedCornerShape(50)
}
```

### Compose spacing tokens
```kotlin
import androidx.compose.ui.unit.dp

object IccSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Base = 16.dp
    val Lg = 20.dp
    val Xl = 24.dp
    val Xxl = 32.dp
    val Section = 48.dp
}
```

### Compose login button example
```kotlin
@Composable
fun IccLoginButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .width(80.dp)
            .height(40.dp),
        shape = IccShapes.LoginButton,
        border = BorderStroke(1.dp, Color(0xFF17165C)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF17165C)
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(
            text = "Login",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
```

### Android implementation notes
- Use `PageBackground` for the root screen background.
- Use `CardBackground` for cards, dialogs, and form surfaces.
- Use `MutedBackground` for input fills, inactive sections, and skeletons.
- Use `TextPrimary` and `TextSecondary` for readable content.
- Use the same semantic status colors as the website.
- Keep design tokens centralized; do not scatter raw hex values throughout screens.
- Use Material components only after applying the ICC theme so default Material colors do not leak into the UI.
- Use `dp` for dimensions and `sp` for text.
- Support both light/dark system settings only if a separately defined dark palette is implemented; do not automatically invert these light-theme colors.

---

## 17. Website Source Mapping

The following current repository files were used as design references:
- `design.md` — product direction, brand, color palette, typography, layout, components, page patterns, accessibility.
- `src/index.css` — Tailwind theme tokens, focus outline, reduced-motion rules, button/card/input CSS.
- `src/App.tsx` — application route and page/component structure.

Key CSS values verified in `src/index.css`:
- Primary: `#FF9933`
- Primary dark: `#E87516`
- Navy: `#000080`
- Navy light: `#4B6CB7`
- Page: `#F8FAFC`
- Card: `#FFFFFF`
- Muted: `#F1F5F9`
- Strong text: `#0F172A`
- Muted text: `#475569`
- Border: `#E2E8F0`
- Strong border: `#CBD5E1`
- Base transition: `180ms`
- Standard card radius: `16px`
- Standard input/button radius: `12px`

---

## 18. Design Review Checklist

Before shipping any website or Android screen, verify:

- [ ] Uses the ICC color tokens; no unnecessary one-off colors.
- [ ] Page background is `#F8FAFC`.
- [ ] Cards and primary content surfaces are `#FFFFFF`.
- [ ] Borders use `#E2E8F0` or `#CBD5E1`.
- [ ] Text uses `#0F172A` / `#475569`.
- [ ] Saffron is reserved for primary actions and deliberate highlights.
- [ ] Navy is used for trust, navigation, headings, and secondary actions.
- [ ] Radius and spacing follow the defined scales.
- [ ] Buttons have default, pressed, disabled, loading, and focus states.
- [ ] Forms have visible labels, inline validation, and preserved input.
- [ ] Loading, empty, error, and success states are designed.
- [ ] Mobile layout has no overflow or clipped content.
- [ ] Android touch targets are at least 48dp.
- [ ] Accessibility contrast, TalkBack/keyboard navigation, and text scaling are checked.
- [ ] The experience remains clear, trustworthy, and efficient.
