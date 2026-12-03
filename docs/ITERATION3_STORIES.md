# Iteration 3 — Delivery and acceptance record

Team: Shuo Ren, Jiawei Zhao, Xiangzhong He, Zhenye Chi.

## Scope and status

US6 and US8 already existed in the original backlog. Earlier records marked
them Done while the shared main application lacked their complete UI/storage
integration. This iteration supplies that missing delivery. Do not count the
same fully completed story twice: document the prior limitation and confirm
the iteration baseline with the instructor if the earlier Done status was accepted.

Implementation status after this 30-step sequence: integrated into the working
project. Automated checks: see verification results. Manual group acceptance,
outside-user evidence, and teacher acceptance: record actual results separately.

## US6 — Save and restore my work

As a student, I want my assignments and study progress saved on this computer
so that I can continue after restarting the app.

- If I add, edit, delete, or complete an assignment/step successfully, then the change is saved.
- If I close and restart, then assignment IDs, details, steps, and completion states return.
- If the data file does not exist, then the app starts with an empty list.
- If a save fails, then the app reports the failure and retains the previous state.
- If existing data is invalid, then the app reports the problem and preserves the file.

## US8 — Safely clean up historical Canvas imports

As a student, I want to choose which saved Canvas tasks to keep so that I can
remove old imports without losing manual tasks or progress I still need.

- If I open the saved-task picker, then all current Canvas tasks start checked.
- If I filter the list, then hidden selections remain selected until explicitly cleared.
- If I choose to remove tasks, then the confirmation displays assignment and step counts.
- If I cancel, then stored data is unchanged.
- If I confirm, then a pre-cleanup backup succeeds before replacement is saved.
- If backup or saving fails, then the cleanup aborts and the previous state remains.
- If cleanup succeeds, then manual assignments and steps for retained tasks remain.
- If local tasks or steps change, then no Canvas records are modified.

## Checks still to record before submission

- Complete the current iteration's weekly logs with actual hours and work.
- Write the current iteration's team self-assessment and maintain the Drive Project Plan.
- Record actual manual acceptance results; do not prefill names or Passed results.
- Finish the assigned outgoing peer review and individual reflection by their deadlines.
- Confirm all 30 real commits reached main and all members used their own natural-name authorship.
- Verify a fresh download builds, document remaining limitations, and tag the verified main commit v0.3.0.
- A tag operation is not a code commit. This guide does not create or push the tag automatically.
