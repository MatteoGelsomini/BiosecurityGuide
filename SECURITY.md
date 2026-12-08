# Security policy

## Report privately

Do not open a public issue for a suspected vulnerability, exposed credential, private certificate or personal-data leak.

When private vulnerability reporting is enabled, use this repository's **Security → Advisories → Report a vulnerability** option. If that option is unavailable, email [support@matteogelsomini.com](mailto:support@matteogelsomini.com) with a short, non-sensitive description and ask for a private handoff.

Include the affected version/commit and platform, expected impact, and reproduction steps using fictional data. Never send passwords, signing keys, keystore files, access tokens, real shipment/customer records or personal certificates. For an accidentally exposed secret, tell us its type and location without repeating its value; its owner should revoke or rotate it promptly.

Maintainers will assess the report privately and coordinate a fix and disclosure where appropriate. No response-time guarantee or bounty programme is offered.

## Supported versions

Before the first public release, security fixes target the current development branch. After publication, fixes target the latest published release; support for older releases is not guaranteed. Include your exact version so maintainers can assess the issue.

## Security boundaries

The guide, search and quizzes run locally. Public build jobs must never receive Android signing credentials or Google Play access. Signing and store delivery use a separate maintainer-controlled process. Unsigned build artifacts are not Android installation packages.

Dependency updates, source/privacy checks and review help protect the project. None guarantees that all vulnerabilities, unknown secrets or personal details have been detected. Treat exported profiles and diagnostic material as potentially private.

Incorrect or outdated reference content belongs in the content-correction form unless the report also exposes private information or a software vulnerability.
