# Release key recovery runbook

The stable `CN=Moonbell` key is the update trust anchor for sideloaded APKs. Losing it
breaks in-place updates; leaking it allows someone to sign a malicious update. This
runbook is for the release owner. It intentionally contains no key material, passwords,
fingerprints or private locations.

## Principles

- Keep the keystore encrypted at rest and offline.
- Keep the keystore password in a password manager, separate from the keystore copies.
- Keep at least two geographically separated copies.
- Never commit, upload, paste, screenshot or email the keystore or password.
- Treat any machine that has held the key as trusted; do not perform recovery on a
  shared or unmanaged machine.

## Backup

1. Make an encrypted offline copy of the release keystore.
2. Store the password in the password manager, not with the keystore.
3. Make a second copy on separate offline media.
4. Label the media by date and purpose, but do not write the password on it.
5. Store the two copies in different physical locations.

## Verify without exposing secrets

1. Restore one encrypted copy into a private temporary directory.
2. Unlock it with `keytool` using the password prompt, not a command-line argument.
3. Confirm the alias exists and the certificate is valid.
4. Derive the public certificate SHA-256 fingerprint.
5. Compare that fingerprint with the value recorded from a known-good release APK.
6. Delete the temporary directory securely.

Record only the rehearsal date, tool versions, alias name and confirmation result in a
private operations log. Never record the password, keystore contents or private key.

## Rehearse recovery

Run this drill at least every six months and after any change to the keystore, password,
password manager or primary computer:

- Start from the offline copy, not the primary machine's working copy.
- Restore and verify it in a clean private directory.
- Confirm the public fingerprint matches the known-good release.
- Build or sign a throwaway artifact only if necessary, then delete it securely.
- Confirm that the GitHub Actions secret values still correspond to the current backup.
- Record the rehearsal result in the private operations log.

If the drill fails, treat release signing as unavailable until a new verified backup is
created.

## Compromise response

If the key or password may have been exposed:

1. Stop using the exposed material and revoke access to the release workflow if needed.
2. Determine what could have been signed with it.
3. Rotate the key only with a user-communication plan: existing installs cannot treat a
   different key as an in-place update.
4. Coordinate with distribution channels before shipping a new trust anchor.
5. Review the release workflow and machine access before creating a replacement backup.

## Release workflow consistency

GitHub Actions currently reads these protected repository secrets:

- `MOONBELL_KEYSTORE_BASE64`
- `MOONBELL_KEYSTORE_PASSWORD`
- `MOONBELL_KEY_ALIAS`
- `MOONBELL_KEY_PASSWORD`

After a backup restore or rotation, update these protected secrets through GitHub's
secret-management UI, then run the release workflow in dry-run mode and verify both APKs
before publishing.
