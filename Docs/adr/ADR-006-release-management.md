# ADR-006 — Release management

## Decision
Use semantic version tags vMAJOR.MINOR.PATCH on main commits. Wait for successful push CI on the exact commit, Terraform validation and AWS acceptance before tagging. The release workflow checks main ancestry and successful CI, downloads the three existing artifacts, packages versioned assets, records commit and CI run, computes SHA-256 and uploads a release artifact and draft GitHub Release. No recompilation or AWS deployment. Review Terraform and E2E evidence for the same deployed build before manually publishing the draft; these two checks are not automated release gates yet.

## Usage
`git pull --ff-only`, check CI and deployment evidence, then `git tag -a v1.0.0 -m 'Quiz Arena 1.0.0'` and `git push origin v1.0.0`. Do not tag before CI completes. If CI artifacts expired, rerun CI for that commit before retrying. Never move a published version tag; use a new version. Draft release assets persist separately from Actions artifact retention. If a draft already exists, inspect it before retrying; the workflow does not overwrite existing releases.

## Trade-offs
No release branch needed for this lab. Explicit tags and draft review prevent accidental stable publication. Terraform and AWS acceptance remain manual gates because current acceptance workflow does not attest deployed commit identity. GitHub Releases uses contents:write; no AWS credentials required. Build artifacts are reused rather than rebuilt. No release tag or deployment created by this ADR.
