# Spike #455: evidence index

| Claim | File | Produced by |
|---|---|---|
| Plan, and its amendment before validation scoring | `plan.md`, `raw/labbook.md` | written before scoring |
| Validation phone run complete, one restart | `raw/phone-val.log` | `run_phone_val.sh` |
| Validation data source, sizes and checksums | `raw/downloads.tsv`, `raw/checksums.txt` | `prepare_validation.py`, download log |
| No speaker or conversation overlap with EdAcc test | `raw/labbook.md` | ad hoc query recorded in the lab book |
| Offline marker reproduces all validation marks | `raw/labbook.md` | `veto.py check` |
| Conversational trigram counts and size | `raw/labbook.md` | `kn.py build` |
| Original selection fell in the curve's gap | `raw/labbook.md` | first `veto.py tune` run, recorded before rerunning |
| Tuning curve, grids and chosen settings | `raw/veto-tune.json`, `raw/veto-tune.log` | `veto.py tune` |
| Validation and VCTK curves and results | `raw/veto-final.json`, `raw/veto-final.log` | `veto.py final` |
| Marks removed by the abbreviation list on validation | `raw/labbook.md` | ad hoc query recorded in the lab book |
| VCTK has 243 wrong words | `raw/veto-final.json` (errors marked fractions) | `baseline.marking` |
