---
name: kinetic-design
description: >-
  Project visual design system and frontend UI guidelines for E-Commerce Platform (KINETIC).
  Use this skill whenever creating, redesigning, styling, or reviewing any frontend page,
  component, modal, drawer, dashboard, or visual token in frontend/.
---

# KINETIC Design System (`kinetic-design`)

Follow this design system for every page, component, modal, drawer, and dashboard in `frontend/`.

## 1. Visual Direction: Matte Obsidian & Warm Titanium Amber

- **Default Polarity:** Deep Matte Obsidian Dark Mode (`data-theme="dark"` default when no user preference is saved in `localStorage`), with a cohesive Warm Alabaster Light Mode (`[data-theme="light"]`) toggle preserved in `Navbar.tsx`.
- **Signature Surfaces (Dark Default):**
  - Canvas background: `#0c0a09` (`--bg-canvas`)
  - Elevated card / drawer / modal surface: `#161311` (`--bg-surface`)
  - Inset media frame / input well: `#0f0d0b` (`--media-well`)
  - Translucent glass navbar: `rgba(20, 17, 15, 0.84)` (`--bg-elevated`) with `backdrop-filter: blur(18px)`
  - Subtle chip / secondary fill: `#221d19` (`--bg-subtle`)
- **Signature Accent & Rim Glow (Zero Purple/Pink):**
  - Primary Brand Gradient: `linear-gradient(95deg, #f59e0b 0%, #f97316 58%, #fb923c 100%)` (`--brand-gradient`)
  - Solid interactive accent: `#f59e0b` (`--accent`) / hover `#fbbf24` (`--accent-hover`)
  - Hairline borders: `rgba(251, 191, 36, 0.13)` (`--border-subtle`) and `rgba(251, 191, 36, 0.28)` (`--border-strong`)
  - Ambient hardware halo (`--hero-glow`): radial warm amber (`rgba(245, 158, 11, 0.34)`) to copper (`rgba(249, 115, 22, 0.18)`) fading cleanly to `transparent`.
- **Semantic Status Colors:**
  - Success / In Stock: `#2dd496` (soft `rgba(45, 212, 150, 0.15)`)
  - Warning / Warm Trust Highlight / Live Stock Star: `#fbbf24` (soft `rgba(245, 158, 11, 0.16)`)
  - Danger / Out of Stock / Errors: `#ff5c72` (soft `rgba(255, 92, 114, 0.16)`)
- **Typography:**
  - Display headings: `'Space Grotesk', 'Plus Jakarta Sans', system-ui, sans-serif` (`--font-display`)
  - UI & body copy: `'Plus Jakarta Sans', system-ui, sans-serif` (`--font-body`)
  - Numeric prices, stock counts, metrics, order IDs: always include `.tabular-nums` (`font-variant-numeric: tabular-nums`).

## 2. Core Layout & AirPods-Style Motion Grammar

1. **Floating Glass Pill Navbar (`Navbar.tsx`):**
   - Contained inside `.container` as a floating rounded glass bar (`border-radius: 18px`, `border: 1px solid var(--border-subtle)`, top inset margin) rather than an edge-to-edge solid strip.
   - Left: Rounded obsidian brand badge (`36x36`, `border-radius: 11px`) with warm Titanium Amber stroke + `KINETIC` wordmark.
   - Center: Clean view links (`Home`, `Shop`, `Orders` [customer-only], `Admin` [admin-only]) + compact rounded search pill.
   - Right: Theme toggle (`Sun`/`Moon`), auth/verification status chips, and radiant Cart pill with amber badge count (hidden for `ADMIN`).

2. **Atmospheric Hero Stage with Scroll-Zoom Depth (`HeroSection.tsx`):**
   - Framed dark hero banner card (`border-radius: 26px`, `border: 1px solid var(--border-subtle)`) with deep warm obsidian left side and radial amber-copper lighting on the right.
   - Left side hierarchy: crisp display headline -> concise 1-sentence subtitle -> radiant gradient pill primary CTA (`Shop Now` -> `--brand-gradient`) + optional Admin `Manage Store` pill.
   - Right side: **Borderless studio hardware visual** blended seamlessly into the warm amber glow via CSS radial `mask-image`, paired with scroll-linked depth zoom (`useScroll` + `useTransform` on exit) and subtle pointer tilt — **do NOT place a boxed product/price card inside the Hero banner**.

3. **Featured Product Cards (`CatalogSection.tsx` & `ProductCard.tsx`):**
   - Rendered cleanly after the interactive `LaunchShowcase` section (`Navbar -> Hero -> LaunchShowcase -> Featured Products`, without a marquee ticker).
   - Section title (`Featured Products`) paired with spring-animated category filter pills (`layoutId="category-pill-indicator"`) and sort selector.
   - Card anatomy: `var(--bg-surface)` outer card, inset dark rounded `.product-media` frame, real stock badge, warm amber availability row (`Ready to ship · N available`), bold price (`.tabular-nums`), and **pill-shaped translucent `Add to Cart` button** with warm amber border that fills with `--brand-gradient` on hover (or `Manage in Admin` when `isAdmin`).

4. **AirPods-Style Sticky Cinema & Interactive Lineup Stage (`LaunchShowcase.tsx`):**
   - Sticky viewport stage (`min-height: 230vh`) choreographed with `useScroll` + `useSpring` + `useTransform`:
     - Scroll-scrubbed hardware scale/zoom beats (`0.9 -> 1.14 -> 1.22 -> 1.0`), vertical chapter progress indicator (`01` / `02` / `03`), and smooth crossfading narrative chapters.
     - Interactive category lineup pills (`Keyboards`, `Studio Audio`, `Desk Tech`) dynamically switching the showcased product photo, live stock count, build spec pill, chapter description, and HTML5 `<canvas>` wave pattern behind the hardware stage.
     - Preserve `<MotionConfig reducedMotion="user">` and `overflow-x: clip` so sticky scroll works smoothly without horizontal overflow.

5. **Curved Fly-to-Cart Motion & Floating Cart Dock (`FlyToCartLayer.tsx` & `QuickCartDock.tsx`):**
   - Clicking `Add to Cart` detaches a rounded clone of the source product photo (`FlyToCartLayer`) that swings down-left and curves cleanly into a bottom-right circular `QuickCartDock` (`dock-thumb-btn` with quantity badge + circular gradient `CART` orb), morphing from rounded rectangle to `50%` circle as it merges.
   - Keep `.toast-banner` anchored on the bottom-left (`max-width: calc(100vw - 6.75rem)` on `<= 680px`) so feedback pills never overlap the floating bottom-right `QuickCartDock`.
   - Omit duplicate bottom CTA buttons (`Reserve Now` / `Specs & Quick View`) in `LaunchShowcase.tsx`.

6. **Modals, Drawers & Role Separation (`ProductQuickView`, `AuthModal`, `CartDrawer`, `OrdersView`, `AdminDashboard`):**
   - Keep `QuickView` media isolated inside `.quickview-media-wrap`/`.quickview-media` (never reuse card `.product-media` aspect-ratio alongside `height: 100%`), always include stock status + top-right close button.
   - Never allow `ADMIN` users to access customer `Cart` or `Orders` (`403 FORBIDDEN` on backend + UI management-only mode).
   - Never render fake ratings or fake stock; wire every number to live API state and verify both Dark Mode & Light Mode contrast plus `375px` mobile zero horizontal overflow.
