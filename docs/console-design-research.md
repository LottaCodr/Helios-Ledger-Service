# Operator console: design research and release boundaries

Research date: 2026-12-17. This review covered public Figma Community listing descriptions and public previews, not editable source files, measured design tokens, or observed usability sessions. The Figma connector does not provide Community search; it requires a file supplied by the user or accessible through a published team style. Consequently these references are directional inspiration, not a claim that an individual Figma design was inspected or copied. No Figma assets were imported.

## References and design decisions

| Reference | Published description | Applied here |
| --- | --- | --- |
| [UI Prep Data Tables by Molly Hellmuth](https://www.figma.com/community/file/888102678933348280/ui-prep-data-tables) | Responsive data tables with variants and auto layout; the author describes the kit as WCAG 2.1 accessible. The listing states CC BY 4.0. | A semantic, horizontally scrollable account/journal table; distinct loading, no-data and filtered states; columns preserve the underlying information. This implementation is not automatically WCAG compliant because a reference claims accessibility. |
| [Dashboard Design System by ByeWind](https://www.figma.com/community/file/1181054157767467767/dashboard-design-system) | Describes a component-based admin dashboard system including navigation, filters, data tables and pagination. The listing states CC BY 4.0. | Consistent workspace navigation, table controls, predictable spacing, status labels and pagination. Decorative placeholder analytics were deliberately excluded. |
| [Responsive Data Table Layout](https://www.figma.com/community/file/1459537465492552045/responsive-data-table-layout-fully-customizable) | Describes a customizable responsive table for admin/data interfaces. | Preserve tabular relationships and allow horizontal scrolling on narrow screens instead of silently dropping columns. |
| [Empty state UI Design](https://www.figma.com/community/file/1268844607722961234/empty-state-ui-design) | Describes clear guidance when there is no data. | Differentiate no accounts, filter results and empty later pages; retain a way back to the previous page. |

Pattern references are not copied components. Independently verify licenses and attribution if source files, assets, or derivatives are used later. Use [W3C table guidance](https://www.w3.org/WAI/ARIA/apg/patterns/table/) and [WCAG contrast guidance](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) for implementation and independent accessibility testing.

## This iteration

- Reduced promotional copy so account status, filters and entries remain the primary workspace.
- Require HTTPS for token entry except loopback development, verify a read-scoped token with the API before indicating a connected session, omit ambient cookies and disallow redirected API requests. Tokens stay in memory and are cleared on disconnect/reload; no OIDC login has been implemented.
- Preserve pagination on an empty later page, label tables and active navigation, add a skip link and focus treatment, and improve secondary text contrast. Responsive layout still needs real-device and assistive-technology testing; no accessibility conformance is asserted.
- No external font requests; no synthetic account or transaction data.
- Add interaction tests for connection verification, failed login/retry, disconnect, invalid API responses and empty-page recovery. Unit tests cover exact monetary formatting and HTTPS origin checks.

## Production release gates still open

The service is **not production ready for real money** based on the frontend work in this iteration. Before release, complete and independently validate: the balanced accounting model and safe migration of existing history; database-enforced journal/tenant invariants; complete idempotency reservation and stable replay receipts; OIDC provider integration with JWKS/audience and session security; durable outbox delivery and consumer deduplication; external reconciliation and recovery procedures; secret rotation and deployment configuration; auditability, backup/restore drills, monitoring and load/failover tests. Review the existing `README.md` and `docs/project-assessment.md` for details. Do not backfill or rewrite existing ledger history without an approved accounting and migration plan.

For the UI, add a real identity-provider flow and session expiration behavior, end-to-end tests against an actual running service, keyboard/screen-reader and contrast testing across supported browsers and devices, operator research, and a deployment-specific security review. A successful npm audit or unit test suite alone is not a production security assessment.
