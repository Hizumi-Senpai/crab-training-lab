# Scoped v1.6 release risk disposition

2026-12-25. This is an engineering scope review, not full P8 sign-off
or a declaration of RuneLite acceptance. Keep the P8 strict gate
blocked until actual evidence closes its requirements. No purchases
solely for testing, no game input automation.

| Full P8 gate | Candidate treatment | Remaining evidence |
|---|---|---|
| Equip unlocks | Explicit level/quest checks; owned reward previews marked hypothetical; uncertain gates conservative | Live available-gear checks, inaccessible quest cases deferred |
| Ammo/fuel state | Compatibility and owned quest ammo checks; loaded darts, charges and quantities explicitly assumed | Barbed bolt legality and real loaded-state verification |
| Charge/degradation/recipes | Separate acquisition, recurring costs, ready pools; unknown costs not free; experimental progression | Actual charged states, recipes, degradation and quantities; no guarantee |
| Effect rounding/XP | Direct selected-skill XP, special attacks excluded, independent numeric fixtures; disputed effects warned | Hopper, Obligator, Scythe, set interactions and actual XP drops |
| Defensive training XP | Selected stance modeled; reference lower-level and defensive vectors | Manual Defence samples, including available Ranged/Magic |
| Prayer sustain | Continuous selected prayer and explicit restoration assumptions | Live unlock and prayer drain/restore checks |
| Salamander Scorch | Compatible tar required in Worn; assumed supply in estimates | Live fuel use/attack timing if available |
| Quiver recovery | Manual recovery confirmation, actual secondary ammo container/priority where observed | Actual upgrade mapping and charge consumption |
| Barbarian Smithing | Completed quest or worn evidence only | Partial unlock states remain conservative |
| Mage Arena | Manual spell unlock confirmation; manual casting identified; session reset clears assumptions | Actual autocast and Charge behavior |
| Reference discrepancies | Preserve raw reference, explicit Barbed/Hopper/Water/Tome warning in gear, costs and AFK; no implied verified optimum | Actual mechanical evidence, not more identical reruns |
| Live validation plan | User-controlled smoke plan, currently available gear only | Not executed in this checkpoint |
| Scaling regression | Bounded cancellable searches, no partial optimum/cache; measured headless fixtures | In-client FPS, long-session heap and cancellation |
| Worn stat source | Observed unsupported accessories use partial direct stats only; unsupported weapons rejected | Live stats/gear identity checks, no effect inference |

The release candidate keeps the existing numerical model, including
disputed calculations as labeled estimates. This does not resolve the
mechanics. In progression, the general warning is always present
because the route is a multi-stage modeled pool. AFK and cost
previews carry affected selected-kit caveats via the resource ledger.
If live smoke exposes an inaccurate high-impact recommendation,
restrict that path or fix it before submission. No claim of certified
complete equipment coverage.

Fresh reference verification: separate pinned 69eb3b4 checkout,
seven suites/nine tests passed, historical generated sweep rerun
with an explicit fixture list. 6433 numeric rows reproduced
(6430 normal/reference rows plus three conditional Barbed proxies;
reproduction includes known disagreements). No fixture rewritten
to force agreement.

Distribution: code BSD-2-Clause, separate Wiki-derived numerical
data notices retained. Official Plugin Hub README and review policy
checked 2026-12-25; source review and rule compliance remain required.
Indexed RuneScape:Policies states CC BY-NC-SA 3.0 for Wiki text; direct copyright page remains inaccessible. No reviewer or rights-holder confirmation obtained. Maintain
distribution rights gate. Suggested reviewer question: does the
Hub permit bundled attributed numerical TSVs under CC BY-NC-SA 3.0,
distinct from the BSD code, or should we replace/remove them?
Do not infer permission from free distribution or other plugins.

This risk review was recorded before draft publication. Outstanding live and distribution gates remain open.
