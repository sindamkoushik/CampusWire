# Contributing to Global Education News

We welcome contributions—especially verified official education news feeds from underrepresented regions and languages.

## Adding a Verified Education News Source
1. Open `app/src/main/assets/education_sources.json`.
2. Verify the source provides an **HTTPS** RSS 2.0 or Atom 1.0 feed and permits automated fetching (`robots.txt` / Terms of Service).
3. Assign the appropriate `trustTier`:
   - `1`: Official university newsrooms, education ministries, accreditation bodies, or established global education outlets.
   - `2`: Regional education news outlets or accredited education media (requires corroboration before marking `VERIFIED`).
4. Open a Pull Request; GitHub Actions will automatically run unit tests and build the debug APK.
