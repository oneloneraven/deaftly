# Research spikes

A research spike tests whether a technique makes the product better: for example, whether a model, a rule or a scoring method makes Transcribe more accurate. Each spike has a folder here holding its `plan.md`, `results.md` and `raw/` evidence. The spike's own branch is never merged; the results reach `main` in a separate PR.

This page applies to research and development spikes only. Other work, including spikes that only try out a library or a layout, follows the general [definition of done](../definition-of-done.md).

## Directive for Transcribe accuracy research

- **Goal.** Make Transcribe significantly more accurate, with the smallest possible increase in APK size, memory and processor use.
- **Off-the-shelf first, our own where it does better.** Use off-the-shelf components where they do the job. This is research and development: where they fall short, propose and build our own components that beat them.
- **Interrogate every poor result.** Never accept a poor result without finding out why. Show that each component was used the right way, on the right test data, with the right assertions, before concluding anything.

## Definition of done

A research spike is done when every item holds. The plan states how each will be met before any scoring starts.

### The plan

1. **Product measure.** The plan names the measure that shows the product is better. For Transcribe, that's errors in the final transcript after the change is applied, together with the share of messages the change makes worse. Supporting measures, such as how well errors are flagged, can be reported but never decide the outcome on their own.
2. **Cost.** The plan names how APK size, memory and processor use will be measured, and on which device.
3. **Routes.** The plan lists the off-the-shelf route and the route of building our own component, and says which the spike tests and why.
4. **Ceiling.** The plan measures, or names how it will measure, the most the technique could possibly gain. An example is the error rate if the best of the engine's own guesses were always chosen.
5. **Data.** Development and held-out data are separate and named. The held-out data matches the product's real use, and is scored once.
6. **Decision rules.** Adopt, more research and drop are defined before held-out scoring. Any change to them is the owner's decision and is recorded with its reason.

### Before any negative result is written up

7. **Examples.** The result shows real examples of both successes and failures, drawn from the data.
8. **Cause.** The result explains why performance falls short, with evidence. A number on its own is not a cause.
9. **Used as intended.** Each component was used the way it was designed. For example, a model was run on text in the same form it was trained on, or retrained on that form if it wasn't. Anything that was not done is listed.
10. **Right test data and assertions.** The result confirms that the data and the measure test the product claim. Mismatches are stated, along with their effect on the result.
11. **Scoring checked.** The scoring code was read against the examples, and any bug found was fixed and recorded.
12. **Next avenue.** The result names what to try next, and what that would cost.

### The write-up

13. **Scoped verdicts.** Verdicts describe what was tested ("these hand-written rules, as tested, did not reduce errors"), never the whole approach ("grammar checking doesn't work"). A drop applies to an implementation; an approach is dropped only when the avenues the spike listed have been tried, with evidence for each.
14. **Change of direction.** If the owner changes direction while a spike is running, the spike stops and is re-planned against the new direction before work continues. The change is recorded in the lab book.
15. **Evidence.** `raw/` holds the lab book, with every step, change and reason, timestamped, alongside results files and checksums, and a list of every download with its source, size and SHA-256.
