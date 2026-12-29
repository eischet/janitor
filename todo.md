# Janitor – TODO list for Bugs and Features

- we need to consolidate a number of "tool" and "util" classes.
  Candidates found so far: `StringHelpers` (janitor-toolbox) has duplicate methods (`nullOrEmpty` / `isNullOrEmpty` / `isEmpty`,
  `notEmpty` / `isNotNullOrEmpty`); `ObjectUtilities` (janitor-api). `StringHelpers` and `ObjectUtilities` are also used by
  host applications, so renaming or moving them breaks those until they are rebuilt.
