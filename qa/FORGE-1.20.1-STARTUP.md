# Private Forge 1.20.1 startup incident

Scope: the source at 2dcd1b9, official private release 1.0.0, installed mod SHA-256 2252c5f410db3f78ffc9040eeeb9364871ff4cdfc6490b9c5e2b7a24f4c74836, Prism Forge 47.4.32, game runtime Microsoft Java 17.0.15. This is not a new mod build.

Prism stopped in the Forge installer before the game's own logfile or mod initialization. Both failed attempts reported “Processor failed, invalid outputs” for the client slim and extra JARs. The same JarSplitter 1.1.4 inputs and UTC setting reproduced both hashes. Comparing Microsoft Java 17 vs the local Temurin 8u514 used by the prior successful official installer: archive entry order, timestamps, uncompressed sizes and CRC values matched. Compressed sizes differed on 7,135/7,436 slim entries and 10,282/13,517 extra entries. This is a reproducibility issue in the compressed output, not proof of an invalid mod or a GPU crash.

| Generated component | Reproduced rejected SHA-1 (Java 17) | Accepted SHA-1 from original Forge install profile |
|---|---|---|
| slim | 65de7c2f734b5288bfaff943eb9849b979332c47 | de86b035d2da0f78940796bb95c39a932ed84834 |
| extra | 093305ab07def4677e31e58648b25eeeb5815875 | 8c5a95cbce940cfdb304376ae9fea47968d02587 |
| patched Forge client | not reached | 6b7afd53defb7b518a53a39f4ac8bffe6545fa0b |

Restored those three *missing only* derived libraries to Prism's loader cache from the already installed official Forge client. Checked their original Forge profile pins before and after placement. Game Java remains 17. No accounts, logs, saves, mod JARs, source or other instances changed. Do not distribute derived game JARs with this mod. No push or storefront action.

## Verification

The official Forge installer completed in a disposable client directory using the same Microsoft Java 17 after restoring the checked outputs. No checksum was changed or disabled. A separate disposable Forge 47.4.32 client and dedicated server loaded the exact frozen mod, joined the world at 17:37 and equipped the Ward Lantern. Evidence retained in the private local QA workspace (checked mod, source products, server & client logs); not included in the repository. An independent Prism UI fixture was also started but stopped at its Microsoft ownership prompt. No logged-in account or personal world was used; we do not claim a personal authenticated Prism launch or a hardware GPU check.
