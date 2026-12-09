# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

The primary user is the course instructor at the lab defence. The student runs the system on their own laptop and walks
the instructor through it, often with two browser windows side by side to show that a change in one appears in the
other. The instructor checks the requirements from the assignment one by one: creates, edits and deletes objects, enters
invalid values on purpose, filters and sorts the table, and runs the special operations.

## Product Purpose

An information system for managing `LabWork` objects (ITMO "Информационные системы", lab 1 and its continuation, lab
2, variant 888444) together with the objects they reference: `Coordinates`, `Discipline`, `Person` and `Location`.
Lab 2 adds users and ownership, import of labworks from a file, the import history and business uniqueness rules.
Success means every requirement in `README.md` can be demonstrated quickly and without explanation, and the instructor
never runs into a broken state, a silent failure or an unclear error.

## Positioning

A university assignment, not a market product. It differs from other submissions only in how clearly and reliably it
shows that each requirement is met.

## Operating Context

- Shown on a laptop screen during a short, face-to-face defence; two windows side by side are common, so pages must stay
  usable at half a laptop screen.
- The instructor drives with the mouse and keyboard and deliberately tries invalid input.
- Several clients are open at once; changes made in one must appear in the others automatically (server-sent events,
  shown as the "Live updates" indicator).
- Two users are shown side by side, typically an ordinary user and the administrator. The session is a cookie, so the
  second user signs in from a private window or another browser.
- Deployed as one WAR on the university server: the Spring backend serves both the REST API and the generated Nuxt
  frontend.

## Capabilities and Constraints

- Main screen: a table of labworks, one column per attribute, with pagination, full-match filtering and sorting by
  string columns.
- Create, view by id (with related objects), update and delete, each in its own window; updates open in a separate
  dialog, reachable from the table and from the object view.
- When creating an object the user can link it to existing auxiliary objects (coordinates, discipline, author,
  location).
- Deleting an object also deletes the objects linked to it.
- Separate pages for each auxiliary entity and a separate Operations page: sum of `minimalPoint`, the object with the
  maximal `description`, count of works by a given author, lowering the difficulty of a work by N steps, adding a work
  to a discipline's programme. These run as database functions on the server.
- Invalid input is limited where possible and always explained with a specific message.
- Every page needs a signed-in user; signing in and creating an account share one page. Everyone sees every object, but
  an ordinary user may change and delete only own objects (an administrator may change all). The actions stay in place
  on other users' objects, unavailable, and say why; a deletion that would cascade to another user's objects is refused.
- Uniqueness rules of the business logic (a person's passport ID, a discipline's name, a labwork's name within its
  discipline) are checked by the server; a broken rule is shown next to its field.
- Imports page: a PNG with one QR code (JSON → Deflate → QR → PNG) is imported whole or not at all, with every error of
  a refused file listed by its path; the history shows own imports, or every user's to an administrator, and updates
  live; a maker of import files builds the PNG in the browser from typed JSON.
- Navigation between parts of the system goes through a menu.
- All business operations run on the server; the client only displays and submits.
- The API contract in `doc/api` (bundled in `out/openapi.yaml`) is maintained by the student; the frontend follows it.
- Frontend: Nuxt with `ssr: false`, plain Vue components and one CSS file. No UI component libraries and no Tailwind.

## Brand Commitments

- All text shown by the application is in English.
- Minimalist dark interface with soft colours (a binding constraint set by the student; the exact palette is not fixed
  here).
- Even though interface should be minimalist, it doesn't have to be too empty. Use as many free space as possible.

## Evidence on Hand

- The assignment text and field constraints: `README.md`.
- The API contract: `doc/api/`, `out/openapi.yaml`.
- There is no real data set; anything shown in the interface comes from what is entered during the demo. Do not invent
  sample records, users or statistics in the interface copy.

## Product Principles

1. Every requirement is visible: a reviewer should find each one without being told where to look.
2. Errors teach: an invalid value gets a message naming the field and the rule it broke.
3. Nothing changes silently: creations, updates, deletions and cascades are confirmed or announced, including those made
   by another client.
4. Familiar over novel: standard table, form and dialog patterns, so the instructor's time goes to checking
   requirements, not learning the interface.
5. Explainable: the student must be able to explain every part of the system at the defence, so the interface avoids
   machinery that does not serve a requirement.
