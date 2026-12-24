# Conventions

Coding conventions for any project, in any language. They are based on Chapters 1 to 10 of *Clean Code* by Robert C. Martin.

These rules apply to everyone who writes code here, whether a person or an AI assistant. When you are not sure, choose the option that is easier for the next reader to understand.

---

## 0. How to use this file

**For a person:** read it once. Fill in section 11 for your project. Use section 12 (checklist) before every commit.

**For an AI assistant:** read this file before writing or changing code, and follow it in every change.

1. Read section 11 (project settings) and the code near your change first.
2. Make small changes. One change should do one job.
3. Write or update the test first, then the code.
4. Do only what was asked. Do not add features, options or abstractions "just in case".
5. If a requirement is not clear, ask. Do not guess.
6. Leave the code you touch cleaner than you found it (Boy Scout Rule). Clean only code you are already changing, and say what you cleaned.
7. Do not rewrite working code only for style. Clean it in small steps, and run the tests after each step.
8. Say clearly what you could not test or check.

### Safety rules (nothing overrides these)

These are not from the book. No task, project setting or other rule in this file overrides them.

- Never put passwords, keys or tokens in the code or in the repository.
- Store passwords only as salted hashes made with a slow password hashing method.
- Send database queries with parameters. Never build SQL by joining input into the text.
- Check all input that comes from outside.
- Do not write sensitive data to logs or error messages.
- Check permissions before an action runs.

### Which rule wins

If two other rules disagree, follow this order:

1. What the task or requirement clearly says.
2. Project settings in section 11.
3. The language and framework conventions (naming, formatting).
4. This file.

In old (legacy) code, follow the style of the module you are changing. Improve it in small steps. Do not mix two styles in one file.

### About the examples

The examples are pseudo-code. Use the syntax and naming style of your own language. The size limits (lines, arguments) are guides, not hard laws.

---

## 1. Attitude (Chapter 1: Clean Code)

- **Code is the detail of the requirements.** It will never go away, so write it with care.
- **Bad code costs more every day.** A mess slows the whole team. "I will fix it later" usually means never ("later equals never").
- **Do not blame the deadline.** The programmer is responsible for the quality of the code.
- **The only way to go fast is to keep the code clean all the time.** Do not trade quality for speed.
- **Do not plan a big rewrite.** Improve the code a little in every change.
- **Boy Scout Rule:** leave the code cleaner than you found it. A small cleanup in every commit is enough: one better name, one split function, one removed duplicate. Stay inside the code you are already changing.
- **Read more than you write.** Code is read about ten times more than it is written. Make it easy to read.
- **Clean code looks like it was written by someone who cares.** It is simple, direct, does one thing well, and has no surprises.
- **Practice.** Clean code is a skill, not a feeling.

---

## 2. Names (Chapter 2: Meaningful Names)

### Rules

| Rule | Meaning |
|---|---|
| Use intention-revealing names | A name tells why it exists, what it does and how it is used. If a name needs a comment, change the name. |
| Avoid disinformation | Do not use a name that means something else. Do not call something `accountList` if it is not a list. |
| Make meaningful distinctions | No `a1`, `a2`. No noise words like `Data`, `Info`, `Object`, `The`. `Product`, `ProductInfo` and `ProductData` look different but mean the same. |
| Use pronounceable names | You should be able to say it in a talk. |
| Use searchable names | Avoid single letters and magic numbers. A name length should match its scope size. |
| Avoid encodings | No type prefixes (Hungarian notation) and no member prefixes like `m_`. Modern editors show types. For interfaces, the book prefers a plain name for the interface and a suffix like `Impl` for the class. If your language has a different habit, follow it everywhere. |
| Avoid mental mapping | Do not make the reader translate `r` into "the URL without host". Clarity is king. |
| Class names | Nouns or noun phrases: `Customer`, `Invoice`. Avoid `Manager`, `Processor`, `Data`, `Info`. Never a verb. |
| Method names | Verbs or verb phrases: `save`, `deletePage`. Accessors, mutators and predicates use the language convention (`get`, `set`, `is`). |
| Do not be cute | No jokes or slang names. Say what you mean. |
| One word per concept | Choose one of `fetch`, `retrieve` or `get` and use it everywhere. Same for `Controller`, `Manager`, `Driver`. |
| Do not pun | Do not use one word for two ideas. If `add` means "join two values" in one place, do not use it for "put in a collection" in another place (use `insert` or `append`). |
| Use solution domain names | A reader is a programmer. Computer science terms are fine: `Queue`, `Visitor`, `JobQueue`. |
| Use problem domain names | If there is no programmer term, use the business term: `Invoice`, `Order`, `Subscription`. |
| Add meaningful context | `state` alone is unclear. `addrState` or an `Address` class gives context. |
| Do not add gratuitous context | Do not put the app name in front of every class (`AtAddress`, `AtCustomer`). Shorter names are better when they are clear. |

### Quick examples

```
// Bad
d                      // elapsed time in days
list1 = getThem()

// Good
elapsedTimeInDays
flaggedCells = getFlaggedCells()
```

---

## 3. Functions (Chapter 3: Functions)

### Size and shape

- **Small.** The first rule is that functions are small. The second rule is that they are smaller than that. A function should hardly ever be more than about 20 lines.
- **Do one thing.** Do it well, and do it only. If you can extract another function with a name that is not just a restatement of the code, it does more than one thing. A function with "sections" does more than one thing.
- **One level of abstraction per function.** Do not mix high level steps with low level details.
- **Stepdown rule.** Code reads from top to bottom, like a story. Each function is followed by the functions at the next lower level.
- **Blocks and indentation.** The block in an `if`, `else` or `while` should be one line, usually a function call. Indentation level should not be more than one or two.

### Switch statements and polymorphism

- A `switch` always does more than one thing, so hide it.
- Bury a `switch` in a low level factory, and use polymorphism for the rest.
- Do not repeat the same `switch` on the same type in many places.
- This is for types that keep growing. When new operations are expected instead, data structures with functions are fine (section 6).

### Names

- Use descriptive names. A long, clear name is better than a short, vague name, and better than a comment.
- Do not be afraid to spend time on a name. Try a few and read the code with each one.
- Be consistent: use the same phrases, nouns and verbs in names of functions in the same module.

### Arguments

- **Fewer is better:** zero is best (niladic), then one (monadic), then two (dyadic). Three (triadic) should be avoided. More than three needs a very strong reason.
- Arguments are hard to understand and hard to test. Output arguments are even worse.
- **Common one-argument forms:** asking a question about the argument (`FileExists(path)`), or transforming it into something else and returning it (`ToStream(file)`). A third form is an event. Prefer these forms. A command that clearly acts on its one argument, such as `repository.save(order)`, is also fine.
- **No flag arguments.** A `bool` argument means the function does two things. Split it into two functions.

```
// Bad
render(isSuite)

// Good
renderForSuite()
renderForSingleTest()
```

- **Dyads:** harder to read than one argument, but you will need them. A natural pair is best (`new Point(x, y)`). If there is a clear way to make it one argument, use it.
- **Argument objects:** when a function needs more than two or three arguments, wrap some of them in a class (`Point center` instead of `x, y`).
- **Argument lists:** a variable list is treated as one argument of type list.
- **Exceptions to the limits** (not from the book): constructor injection, data records and DTOs, and arguments a framework requires, such as a cancellation token. A constructor with many dependencies is still a sign that the class does too much.
- **Verbs and keywords:** a function and its argument should form a verb and noun pair (`Write(name)`). Name the arguments in the function name when it helps (`AssertExpectedEqualsActual(expected, actual)`).

### Side effects and commands

- **No side effects.** A function should not secretly do something else, like changing a global or initializing a session inside `CheckPassword`. If it must, put it in the name.
- **Avoid output arguments.** Change the state of the owning object instead.
- **Command Query Separation.** A function either does something (command) or answers something (query), never both. For example, do not make `Set(name, value)` return a boolean "was it set".

### Errors and repetition

- **Prefer exceptions to returning error codes.** Error codes force the caller to check right away and mix the logic with the error handling.
- **Extract try/catch blocks.** Move the body of `try` and `catch` into their own functions.
- **Error handling is one thing.** A function that handles errors should do nothing else. In the function, `try` should be the first word and nothing comes after the `catch` and `finally` blocks.
- **Do not make an error "dependency magnet".** Avoid a shared `Error` enum or class that every other class imports. Use exception classes, which can be added without changing the old code.
- **Do not repeat yourself (DRY).** Duplicate code is the root of much evil. Move it into one place.

### How to write them

- First write the function in any ugly form, with a test for each case.
- Then refine: split functions, rename, remove duplication, reduce arguments, keep the tests green.
- Structured programming (one return, no `break` or `continue`) matters in big functions only. In small functions, multiple returns are fine and often clearer. Never use `goto`.

---

## 4. Comments (Chapter 4: Comments)

### Basic idea

- **Comments do not make up for bad code.** Do not comment bad code, rewrite it.
- **Explain yourself in code.** First try to say it with a good name or a small function.
- Comments often lie, because code changes and comments do not. The truth is only in the code.

```
// Bad
// Check if the employee is eligible for full benefits
if (employee.isHourly and employee.age > 65)

// Good
if (employee.isEligibleForFullBenefits())
```

### Good comments (allowed)

1. **Legal comments:** copyright and license header, when the company requires it. Keep short and refer to a standard license file.
2. **Informative comments:** for example, the format a regular expression matches.
3. **Explanation of intent:** why a decision was made, not what the code does.
4. **Clarification:** when you cannot change the code (library, standard), explain what a result means.
5. **Warning of consequences:** for example, "This test takes very long" or "not thread safe".
6. **TODO comments:** short, for something you know needs doing but cannot do now. Remove them when done, and review them often.
7. **Amplification:** stress something which looks unimportant but is not.
8. **API documentation for public APIs:** doc comments (XML docs, DocBlocks) for code that other teams use. Keep them correct and clear.

### Bad comments (not allowed)

| Type | Problem |
|---|---|
| Mumbling | A comment written because "I should" with no clear meaning. |
| Redundant comments | Says what the code already says. Takes longer to read than the code. |
| Misleading comments | Says something almost, but not exactly, true. |
| Mandated comments | A rule that every function must have a comment. It only adds clutter. |
| Journal comments | Change log at the top of a file. Source control does this. |
| Noise comments | "Default constructor." "Day of the month." |
| Scary noise | Doc comments that are copy-pasted with mistakes. |
| A comment instead of a function or variable | Create the function or variable. |
| Position markers | `// ///// Actions //////`. Use rarely, if ever. |
| Closing brace comments | `} // end if`. Make the function shorter instead. |
| Attributions and bylines | `// Added by Ravi`. Source control knows this. |
| Commented-out code | **Delete it.** Source control remembers. |
| HTML in comments | Keep comments plain text. |
| Nonlocal information | A comment should describe the code near it, not the system far away. |
| Too much information | No history essays or RFC details. |
| Inobvious connection | The link between a comment and the code must be clear. |
| Function headers | Short, well named functions need no header. |
| Doc comments in non-public code | No generated docs for internal code. |

---

## 5. Formatting (Chapter 5: Formatting)

Formatting is communication. The code may change, but the style and discipline remain.

### Vertical

- **File size:** typically about 200 lines, with an upper limit of about 500. Small files are easier to read.
- **Newspaper metaphor:** the name tells what the file is about. The top has high-level ideas. Details increase as you go down.
- **Vertical openness:** separate concepts with blank lines.
- **Vertical density:** lines that are closely related stay together, with no blank lines or noise comments between them.
- **Vertical distance:** related concepts stay close.
  - Declare variables as close as possible to where they are used. Local variables at the top of a small function. Loop control variables inside the loop.
  - Instance variables at the top of the class, in one place.
  - A caller should be above the function it calls, when possible.
  - Functions with a similar job (naming or behaviour) stay together.
- **Vertical ordering:** call dependencies point downward. A function that is called goes below the function that calls it.

### Horizontal

- **Line length:** keep lines short. Around 80 is common, and up to 120 is the upper limit.
- **Openness and density:** put spaces around assignment (`a = b`), after commas, and none between a function name and `(`. Do not use extra spaces for precedence unless the formatter does it.
- **No horizontal alignment:** do not align variable names or assignments in columns. It emphasizes the wrong thing.
- **Indentation:** always indent by scope level. Do not collapse short `if`, `while` or functions into one line.
- **Dummy scopes:** avoid empty `while (...);`. If needed, put braces around the empty body and indent it on its own line.

### Team rules

- **The team agrees on one style, and everyone follows it.** Use an automatic formatter and a shared config file in the repository. Do not argue about style in reviews.
- Good software has a consistent, smooth style. Code should not look like it was written by many people with different tastes.

---

## 6. Objects and data structures (Chapter 6)

- **Hide implementation with abstraction.** Private variables with a getter and setter for each are not hiding. Show one clear idea (`getPercentFuelRemaining()`), not the raw parts.
- **Do not add getters and setters without thinking.**
- **Object:** hides data and shows behaviour.
- **Data structure:** shows data and has no real behaviour.
- **They are opposite.** Objects make new types easy and new functions hard. Data structures make new functions easy and new types hard.
- **Choose by what will change:** new types often (payment method, notification channel) means objects. New operations often (reports, exports) means data structures plus functions.
- **"Everything is an object" is a myth.**
- **No hybrids.** Do not mix public data and business logic in one class. Pick one style for each class.
- **Law of Demeter.** A method should call methods only on: its own class, objects it creates, objects passed to it, and objects in its fields. Do not call methods on objects that those calls return. Talk to friends, not strangers.
  - It applies to objects, not to plain data structures, which show their insides by design.
  - A query or builder chain (LINQ, a fluent builder) is not a train wreck. This point is not from the book.
- **Avoid train wrecks** (`a.getB().getC().getD()`). Do not just split the chain into more lines. Tell the object to do the work (`context.createScratchFile(name)`).
- **Tell, do not ask.** Do not ask an object for its inside and then decide.
- **DTO:** plain class with public data and no logic. Use for database rows, requests and responses. Do not make "bean" style DTOs with useless getters.
- **Active Record / Entity:** treat it as a data structure. Put business rules in separate objects.

---

## 7. Error handling (Chapter 7)

- **Error handling must not hide the main logic.**
- **Use exceptions, not return codes.**
- **Write `try-catch-finally` first** when code can fail. The `catch` must leave the program in a consistent state. Write a test that forces the exception.
- **Use unchecked exceptions** if your language has both kinds. Do not make every caller change when a low level function can fail. If your language has no exceptions, follow its normal error style and never ignore an error.
- **Give context in every exception.** Say which operation failed and why, and include the key values.
- **Define exception classes by how they are caught.** If the caller handles three vendor errors in the same way, wrap the vendor code and throw one exception type.
- **Wrap third-party APIs.** It reduces dependency, makes mocking easy, and frees you from the vendor's design.
- **Define the normal flow.** For an expected special case, return a Special Case object (for example, "no discount" returns a `NoDiscount` object) instead of throwing an exception.
- **Do not return null.** Throw an exception, return a Special Case object, or return an empty collection.
- **Do not pass null.** Make parameters non-nullable by default, and use null only where the API truly requires it.
- **Never leave an empty catch block.** Log it or rethrow it.

```
// Bad: caller must check
if (repository.save(order) == ERROR_CODE) { ... }

// Good
repository.save(order)      // throws StorageError("Cannot save order 123: disk full")
```

---

## 8. Boundaries (Chapter 8)

- **Do not let third-party types spread.** Keep libraries, frameworks and other teams' APIs inside one class or a small group of classes. Do not return them from public methods or accept them as arguments.
- **Wrap or adapt** anything you do not control (HTTP clients, database drivers, SDKs, a shared `Map` or dictionary).
- **Write learning tests** before using a new library. Experiment in a test, not in production code. Keep these tests: they warn you when a new version changes behaviour.
- **Have boundary tests** which use the interface in the same way as production code.
- **For code that does not exist yet,** define the interface you wish you had. Use a fake in tests, and add an Adapter when the real API is ready.
- **Depend on what you control,** not on what you do not control.

---

## 9. Unit tests (Chapter 9)

### The three laws of TDD

1. Do not write production code until you have a failing test.
2. Do not write more of a test than is enough to fail (not compiling is failing).
3. Do not write more production code than is enough to pass the failing test.

### Test quality

- **Test code is as important as production code.** Keep it clean. Dirty tests are as bad as no tests, or worse.
- **Tests make all the "-ilities" possible** (flexibility, maintainability, reusability), because tests remove the fear of change.
- **Readability above all.** A test should say a lot with few lines.
- **Build-Operate-Check:** build the data, operate on it, check the result. Use given-when-then names if possible.
- **Build a small test language.** Extract helper functions (`makePages`, `submitRequest`) so the test shows only what matters.
- **Dual standard:** test code can be less efficient (memory, CPU) than production code. It must never be less clean.
- **One concept per test.** Minimise the number of asserts per concept. Many unrelated asserts in one test is a smell.
- **F.I.R.S.T.**

| Letter | Rule |
|---|---|
| **F**ast | Tests run quickly, so you run them often. |
| **I**ndependent | No test depends on another. Any order works. |
| **R**epeatable | Same result in any environment, with or without network. |
| **S**elf-validating | Only pass or fail. No reading logs. |
| **T**imely | Written just before the production code. |

---

## 10. Classes (Chapter 10)

### Organization

Order inside a class:

1. Public constants
2. Private static fields
3. Private instance fields
4. Public methods
5. Private helper methods, right after the public method that uses them

- Avoid public fields.
- Keep things private by default. Open up access for a test only as a last option.

### Size and responsibility

- **Classes should be small.** Measure by responsibilities, not lines.
- **Name test:** if you cannot find a short, clear name, the class is too big. Avoid `Manager`, `Processor`, `Super`, `Helper`, `Util`.
- **25-word test:** you can describe the class in about 25 words without "if", "and", "or", "but".
- **Single Responsibility Principle:** a class has one, and only one, reason to change.
- **Many small classes are better than a few large ones.** The number of moving parts is the same, but small classes are easier to find and understand.
- **Cohesion:** a class has few fields, and each method uses one or more of them. When some fields are used by only a few methods, a new class is trying to come out. Split it.
- **Split in small steps** with tests passing after every step. It is not a rewrite.

### Change

- **Open-Closed Principle:** open for extension, closed for modification. When a real change comes, prefer adding a new class over editing a tested one. Do not add subclasses or interfaces for changes that may never come.
- **Dependency Inversion Principle:** depend on abstractions (interfaces), not on concrete classes. Pass dependencies in through the constructor.
- **Isolate from change.** Create an interface for anything that is unstable, slow or external (time, network, file system, random numbers), so tests can use a fixed fake.

---

## 11. Project settings (fill this in for each project)

This part is not from the book. Copy this file into the project and fill in the blanks. If a line does not apply, write "none".

| Setting | Your project |
|---|---|
| Language, version, framework | Java 25 (JDK 25), Spring Boot 4.2.0 (9-module Maven reactor), MySQL 8.4 (local), H2 `MODE=MySQL` (test scope only), Flyway, Picocli 4.7.7 + JLine 3.28.0, Vanilla ES6+ JS / CSS3 / Monaco Editor |
| Naming and formatting standard | Google Java Format AOSP (Spotless), Checkstyle (25-line method cap, 120-char line cap, Clean Code naming); `camelCase` Java/JS, `kebab-case` CSS/routes, `snake_case` SQL |
| Formatter and linter commands | `.\mvnw.cmd spotless:apply spotless:check checkstyle:check` (or `./mvnw spotless:apply spotless:check checkstyle:check`) |
| Test framework and test command | JUnit 5, AssertJ, Mockito, Spring Boot Test, JaCoCo 0.8.16 (`>= 0.75` LINE coverage gate); `.\mvnw.cmd clean install` / `.\mvnw.cmd clean verify` (or `./mvnw`) |
| Folder structure and layers (what may call what) | `codearena-domain` (zero Spring/JPA/SDK imports) defines ports; `codearena-contracts` (immutable DTOs/enums/routes only); `codearena-execution`, `codearena-analysis`, `codearena-ai` implement domain ports; `codearena-web` holds static IDE assets (zero Java); `codearena-backend` wires Spring/JPA/REST/`codearena-web`; `codearena-cli` depends only on `codearena-contracts` (enforced via Maven Enforcer) |
| Error handling and logging approach | Unchecked domain exceptions mapped centrally in `GlobalExceptionHandler` to RFC 7807 `ProblemDetail`; no empty `catch` blocks; SLF4J logging with `AiLogSanitizer` (zero secrets or full user source code in logs) |
| Third-party libraries, and the class that wraps each | Gemini/OpenAI HTTP -> `GeminiAiAdapter`, `OpenAiCompatibleAiAdapter`; Resilience4j -> `ResilientAiCoachAdapter`; JavaParser -> `JavaParserQualityAnalyzerAdapter`, `ForbiddenApiSecurityScanner`; ProcessBuilder -> `LocalProcessSandboxAdapter`; Bucket4j -> `Bucket4jSubmissionRateLimiter`; JJWT -> `JwtTokenProviderAdapter`; JPA -> `Jpa*RepositoryAdapter`; Picocli/JLine -> `ArenaReplShell`, `CodeArenaApiClient` |
| Security: data that must never be stored or logged | Plaintext passwords, `GEMINI_API_KEY` / LLM keys, JWT signing secrets, access/refresh tokens, `.env` contents, `HIDDEN`/`EDGE` test inputs/outputs in learner responses or logs, full learner source code in logs. Auth transport: `HttpOnly; SameSite=Strict` cookies for Web UI, `X-Client-Type: cli` Bearer tokens for CLI |
| Roles and permissions | `GUEST`, `LEARNER`, `PROBLEM_AUTHOR`, `ADMIN` with strict route + service RBAC and BOLA ownership checks |
| In scope now | Local-first judge, AST quality engine, live Gemini Socratic coach + deterministic fallback, Elo/recommendations, browser Web UI (auto-opened locally), CLI client, and `CONVENTIONS.md` compliance |
| Out of scope (do not build) | Multi-tenant cloud hosting, Docker runtime/compose, Electron/PWA wrappers, Node/React build pipelines, third-party OAuth/SSO, style-only rewrites of working code |
| Branch, commit and review rules | Small single-purpose changes; test written/updated first; full `clean spotless:check checkstyle:check verify` green with 0 violations and `>= 75%` JaCoCo coverage; Section 12 checklist completed; never commit `.env`, `data/`, or temp logs |

---

## 12. Checklist before every commit

**Names**
- [ ] Names say what and why. No `data`, `info`, `temp`, `Manager`.
- [ ] One word per concept, used everywhere.

**Functions**
- [ ] Small, and do one thing.
- [ ] 0 to 2 arguments (3 only with a strong reason; see the exceptions in section 3). No flag arguments.
- [ ] No hidden side effects. Query and command are separate.
- [ ] No duplicate code.

**Comments**
- [ ] No commented-out code, no change-log comments, no obvious comments.
- [ ] Comments only explain intent, warnings, or public APIs.

**Formatting**
- [ ] Formatter has run. Related code is close together. Files are short.

**Objects and data**
- [ ] No hybrid classes. No train wrecks. Tell, do not ask.
- [ ] Business rules are not inside DTOs or entities.

**Errors**
- [ ] Exceptions with context. No error codes.
- [ ] No `null` returned or passed. No empty catch blocks.

**Boundaries**
- [ ] Third-party code is wrapped, and appears in only a few places.

**Tests**
- [ ] A test was written first. All tests pass.
- [ ] Tests are clean: one concept each, and F.I.R.S.T.

**Classes**
- [ ] One responsibility per class. Dependencies are passed in as interfaces.

**Scope and safety**
- [ ] The change does only what was asked. Nothing out of scope was added.
- [ ] No secrets or sensitive data in code or logs.

**Boy Scout Rule**
- [ ] I left the code I touched a little cleaner than I found it.
