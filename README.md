# Course Compass

JavaFX desktop assignment planner for Team C: Shuo Ren, Jiawei Zhao,
Zhenye Chi, and Xiangzhong He. This is the team's integrated Iteration 3 implementation. Teacher acceptance,
outside-user acceptance, and individual work records are separate checks.

## Features

- Add, edit, and remove manual assignments with course, title, optional due date, and points.
- Add/remove assignment-specific study steps and mark them complete or incomplete.
- Search saved tasks by course and assignment title. The two filters combine;
  searches are case-insensitive and treat special characters literally.
- Calculate an assignment's what-if percentage, including decimals and extra credit.
  This is not a weighted course-grade calculation and does not update Canvas.
- Save changes automatically and restore tasks and completed steps on restart.
- Test a personal Canvas connection, choose courses by term, and explicitly
  select assignments to import. Reimporting preserves existing study progress.
- Review saved Canvas tasks, choose which to keep, and confirm removals with
  assignment/step counts. A pre-cleanup backup must succeed before deletion.
  Manual tasks and progress for kept tasks are preserved. Cancelling changes nothing.

## Open and run

Use JDK 21 or newer. Open **this folder** in IntelliJ IDEA, reload the Gradle
project after the package/dependency change, and select **CourseCompass Local**
or run Gradle `application > run`. The old `compass.CourseCompassApp` run
configuration belongs to the earlier Swing prototype.

```powershell
.\gradlew.bat clean test installDist
.\gradlew.bat run
```

The desktop launcher is `build\install\CourseCompass\bin\CourseCompass.bat`.
Entry point: `edu.bsu.coursecompass.Launcher`.

## Local data and failure behavior

Data is stored outside the project at `%LOCALAPPDATA%\CourseCompass\assignments.xml`
(or under the home folder when LOCALAPPDATA is unavailable). This keeps the old
reference version's XML format. The backup is `assignments-before-cleanup.xml`.
Do not run multiple copies of the app against the same data file at the same time.

Writes use a temporary file and replacement. A failed save does not commit the
change in memory. Failed backup aborts cleanup. Unreadable existing data causes
an error at startup; the app does not silently overwrite it with an empty list.
For isolated checks, pass `-Dcoursecompass.dataDir=<separate-folder>` to Java.

## Canvas access

In Canvas, open **Account > Settings** and look for **Approved Integrations >
New Access Token**, if personal tokens are enabled by your school. Create a
token for your own development use, set an expiration, and paste it into the
masked field. If token creation is unavailable, use the app's manual features.
Do not share tokens, put them in screenshots, or commit them to Git.

Use your school's Canvas site URL and **Test Connection** before choosing
courses. The app displays account name, user ID, and accessible course count,
including when the count is zero. All Canvas requests are read-only GETs.
Tokens remain in memory and are not written into saved assignment data.
Multi-user OAuth sign-in and assignment submission are outside this version.

## Structure and verification

- `model`: assignment/step rules, filtering, and percentage calculation; no JavaFX.
- `data`: XML storage and backups; no JavaFX.
- `application/PlannerController`: transactions, cleanup preview, and persistence coordination; no JavaFX.
- `canvas`: read-only HTTP client; no JavaFX.
- `ui`: display, dialogs, user events, and background request presentation.
- `CourseCompassApp`: creates the components and starts the window.

Compilation enables `-Xlint:all -Werror`. Behavior tests focus on models,
storage, application transactions, and a local simulated Canvas server.
Each test contains one assertion. Simulated API checks do not prove that a
particular real Canvas account or school permission configuration works.

## Iteration 3 story implementation

**US6 — Save and restore my work:** If I successfully add, edit, delete, or
complete a task/step, then it is saved. If I restart, then the same tasks and
progress return. If saving fails, then an error is shown and the previous
state is retained. If an existing file is unreadable, then it is preserved.

**US8 — Safely clean up historical Canvas imports:** If I choose saved Canvas
tasks to keep, then I see the number of tasks and associated steps to remove
before confirming. If I cancel, then nothing changes. If I confirm, then a
backup is created before saving the replacement. If backup/save fails, then
the operation aborts. Manual tasks and kept progress remain unchanged.

These stories were already in the original backlog. This implementation
completes their local integration; it does not invent two new backlog IDs.

