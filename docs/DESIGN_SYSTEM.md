# UI design system

## Four decisions before any pixel

1. **Who uses it** - the university transport office: one operator at a desk handling dozens of students, who needs to see capacity and queues at a glance and never lose their place.
2. **The one job** - answer "is there a seat, and if not, who is next in line?" quickly and without mistakes.
3. **References** - the restraint and density of Linear and Stripe dashboards (flat white cards, 1px borders, one accent colour), and the **airport departure board** for the way times are presented. The board is the idea that is specific to this product: a trip is a *time* first, so the time is always the largest thing on its row (login screen, dashboard, trip schedule, reservation form).
4. **The hard constraint** - operators work in dense tables for hours, so contrast, row height and scanning speed matter more than decoration. No gradients, no glass, no animation that is not feedback.

## Colour

One neutral ramp, **one** accent, three semantic colours used only for status.

| Token | Value | Use |
|---|---|---|
| `-ink` | `#0B1B3A` | Text (dark navy) |
| `-muted` | `#55607A` | Secondary text |
| `-subtle` | `#8A93A8` | Placeholders and icons only (3.1:1, never used for body text) |
| `-bg` | `#F5F6F8` | Canvas |
| `-surface` | `#FFFFFF` | Cards, tables, sidebar |
| `-border` | `#E3E7EE` | 1px borders |
| `-primary` | `#1D4ED8` | The accent: primary buttons, selection, active nav |
| `-primary-soft` | `#EAF0FF` | Selected rows, active nav background |
| `-success` | `#0E7A4B` | Confirmed, seats available |
| `-warning` | `#9A5B00` | Waiting, nearly full |
| `-danger` | `#B42318` | Destructive actions, errors |

Measured WCAG contrast on white: ink 17.0:1, muted 6.3:1, primary 6.7:1 (white on primary is also 6.7:1). Badges: success 4.8:1, warning 4.8:1, danger 5.7:1 on their soft backgrounds. Everything that carries text meets AA (4.5:1).

## Typography

System UI font (San Francisco on macOS, Segoe UI on Windows) so there is nothing to install. Four sizes: **12** caption, **13** body, **15** card title, **22** page title. Numbers are the exception: KPI values are 26 px and the hero occupancy number is 52 px so that the first thing the eye lands on is the most important figure.

## Spacing, radius, depth

* Spacing scale: 4 · 8 · 12 · 16 · 24 · 32. Space between sections (24) is at least twice the space inside a component.
* Radius: **8** for controls (buttons, inputs, badges are pills) and **12** for cards, tables and dialogs.
* Depth: a 1px border plus one very soft shadow on cards and tables. Only modal dialogs and toasts float higher.

## Layout

```
┌──────────────┬──────────────────────────────────────────────┐
│ Brand        │  Page title                       [Primary]  │
│              │  caption                                     │
│ Dashboard    │                                              │
│ OPERATIONS   │  toolbar: search · filters · actions         │
│  Reservations│  ┌──────────────────────────────────────────┐│
│  Waiting list│  │ table / cards                            ││
│  Seat map    │  └──────────────────────────────────────────┘│
│ SETUP        │                                              │
│  Students …  │                                              │
│ ──────────── │                                              │
│ Undo · user  │                                              │
└──────────────┴──────────────────────────────────────────────┘
```

* Fixed 264 px sidebar, grouped by how often it is used. The **Undo** button lives in the sidebar footer because it applies to every screen, and shows what it would undo.
* One content area; screens swap in place. No extra windows except modal dialogs.

## Components

* **Buttons** - primary (filled blue), secondary (white, border), danger (white, red text), danger-solid (confirmations), ghost, icon-only.
* **Inputs** - 8 px radius, 1px border, blue border on focus. Search box has a magnifier. Field labels are 12 px semi-bold above the control.
* **Tables** - 44 px header on a faint tint, 52 px rows, hover tint, blue-soft selection, status as pill badges. Double-click opens.
* **Status badge** - pill with a dot: Confirmed (green), Waiting (amber), Cancelled (grey). Never used for decoration.
* **Meter** - 8 px bar; blue normally, amber when a trip is full, red when overall occupancy is above 90 %.
* **Dialogs** - one modal pattern for forms, confirmations and the seat picker; validation errors appear inside the dialog and keep it open.
* **Toasts** - bottom-right, fade in 240 ms, stay 3.5 s (errors 6 s), click to dismiss.
* **Departure board rows** - large time on the left, place and bus in the middle, availability on the right.

## Seat selection

A bus is drawn as a real vehicle: a rounded outline, the driver at the front-left, a door at the front-right, two seats, an aisle and two seats per row, a rear bar.

| State | Look | Behaviour |
|---|---|---|
| Available | White, grey outline, thicker bottom edge like a cushion | Hover: blue outline. Click selects. |
| Reserved | Grey fill, muted number | Not selectable when picking. In the admin map a click shows who sits there. |
| Selected | Solid blue, white number | One at a time. |

State is carried by fill **and** weight/contrast, not by hue alone, so the map survives colour-blindness and grey-scale printing. Every seat has a tooltip ("Seat 7 · Name" / "available").

## Motion

120-240 ms, ease-out, only for feedback (toast fade, hover tint). Nothing animates by itself.

## What was deliberately left out

Gradients, glass, neon, emoji icons, a second icon set (Feather only), centred hero layouts, three-identical-cards feature rows, and a dashboard where every number is the same size.
