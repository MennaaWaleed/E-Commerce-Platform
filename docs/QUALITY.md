# Completion and release
- Discovery: confirm user, measurable outcome, rejected case and scope approval. Keep assumptions visible.
- Design: choose ownership, API contract, access rules and failure recovery. Separate proposed changes from implemented ones.
- Implementation: inspect affected callers and unintended edits. For user interfaces cover keyboard, narrow screens, RTL and recovery. For data changes cover duplication, concurrent writes and migration safety.
- Review: record actual result, evidence file and unresolved risk. Failed or unrun criteria remain open. Use one row per independently assessed outcome. Close a task only after the evidence supports its criterion.
- Release: account for all current milestone rows, deployment owner, backup evidence, health signal and rollback decision. Require separate authorization for release.

The checker validates IDs, assignments, states and evidence paths. Reviewers must evaluate the evidence itself. A pass cannot establish correctness or replace a product test.
