# Ward Lantern
A defensive survival lantern for Minecraft Java. Hold it in either hand or place it to keep hostile mobs, incoming arrows and external blasts away. Charge it with amethyst and watch its integrity under pressure.
 
This is a **private source repository**, not a storefront release. One native project per Minecraft version and loader lives under `ports/`. They use the actual respective mod loaders. Do not mix their JARs, and keep a backup before trying a new version.
 
**1.0.0 is reserved for the first public release.** See the [support matrix](SUPPORT-MATRIX.md), [visual review](qa/REVIEW-1.0.0.md) and [exact JAR hashes](qa/official-1.0.0.json). The earlier [private 1.0.1 playtest](qa/PATCH-1.0.1.md) is archived.

## Building
Install the JDK for your target alongside any JDK required by Gradle. Use the Gradle release specified in BUILDING.md. Inside the matching port folder run `gradle build`; the build tools fetch upstream dependencies from those projects' repositories. No Maven caches, Mojang game libraries, packaged distributions, personal profiles or credentials are vendored here.
 
## Review
Read PROVENANCE.md and the compatibility matrix before considering a public release. Public visibility, any licensing grant, and upload to mod platforms are separate decisions.
