# Third-Party Notices

Solipage's own original source code is licensed under the **MIT License** (see [`LICENSE`](./LICENSE)).

Solipage does **not** claim ownership of any third-party library, stylesheet, script, icon set, or font listed below. Each component retains its original copyright and licence. Where a component uses a copyleft licence with a linking exception (specifically `desugar_jdk_libs`), **Solipage itself is not GPL-licensed**.

---

## 1. Runtime Libraries

| Component | Version | Licence (SPDX) | Copyright / Attribution | Upstream |
| --- | --- | --- | --- | --- |
| Readium Kotlin Toolkit (`readium-shared`, `readium-streamer`, `readium-navigator`) | `3.1.2` | BSD 3-Clause (`BSD-3-Clause`) | Readium Foundation / contributors *(exact copyright year header not embedded in AAR; see upstream `LICENSE`)* | https://github.com/readium/kotlin-toolkit |
| Readium CSS (bundled in `readium-navigator`) | `1.0.0-beta.3` | BSD 3-Clause (`BSD-3-Clause`) | Copyright (c) 2017 Readium Foundation. Developers: Jiminy Panoz. | https://github.com/readium/readium-css |
| Readium JS navigator scripts & error document (`readium-reflowable.js`, `readium-fixed.js`, `divinaPlayer.js`, `divinaTouchHandling.js`, `error.xhtml`) | *(bundled in `readium-navigator:3.1.2`)* | BSD 3-Clause (`BSD-3-Clause`) | Distributed as part of Readium Kotlin Toolkit *(no standalone inline licence header inside minified JS files)* | https://github.com/readium/kotlin-toolkit |
| jsoup (`org.jsoup:jsoup`) | `1.18.1` | MIT License (`MIT`) | Copyright (c) 2009-2024 Jonathan Hedley | https://jsoup.org/ |
| `desugar_jdk_libs` (`com.android.tools:desugar_jdk_libs`) | `2.1.5` | GPL v2.0 with Classpath Exception (`GPL-2.0-only WITH Classpath-exception-2.0`) | Google / OpenJDK contributors *(JAR does not embed a `LICENSE` file; see upstream)* | https://github.com/google/desugar_jdk_libs |
| `desugar_jdk_libs_configuration` (`com.android.tools:desugar_jdk_libs_configuration`) | `2.1.5` | BSD 3-Clause (`BSD-3-Clause`) | Copyright (c) 2016, the R8 project authors | https://r8.googlesource.com/r8 |
| AndroidX & Jetpack Compose libraries (`core-ktx` `1.17.0`, `activity-compose` `1.11.0`, Compose BOM `2026.03.01`, `material-icons-extended`, `lifecycle-*` `2.9.4`, `navigation-compose` `2.9.5`, `room-*` `2.8.1`, `fragment-ktx` `1.8.7`, `media3-*` `1.7.1`, `webkit` `1.13.0`, `appcompat` `1.7.0`, `browser` `1.8.0`, `constraintlayout` `2.2.1`, `recyclerview` `1.4.0`, `legacy-support-core-ui` `1.0.0`, `viewbinding` `8.10.1`) | As declared in `gradle/libs.versions.toml` and `readium-navigator:3.1.2` POM | Apache License 2.0 (`Apache-2.0`) | The Android Open Source Project | https://developer.android.com/jetpack |
| Kotlin & kotlinx libraries (`kotlin-stdlib`, `kotlin-reflect`, `kotlin-parcelize-runtime`, `kotlinx-coroutines-*` `1.10.2`, `kotlinx-datetime` `0.7.1`, `kotlinx-serialization-json` `1.8.1`) | `2.2.21` / as listed | Apache License 2.0 (`Apache-2.0`) | JetBrains s.r.o. and Kotlin contributors | https://github.com/JetBrains/kotlin |
| Timber (`com.jakewharton.timber:timber`) | `5.0.1` | Apache License 2.0 (`Apache-2.0`) | Jake Wharton | https://github.com/JakeWharton/timber |
| Kotlin Koi (`com.mcxiaoke.koi:core`) | `0.5.5` | Apache License 2.0 (`Apache-2.0`) | Xiaoke Zhang | https://github.com/mcxiaoke/kotlin-koi |

> **Note on `META-INF` packaging:** `app/build.gradle.kts` excludes `/META-INF/{AL2.0,LGPL2.1}` during APK packaging to avoid duplicate-resource conflicts. This document preserves the required third-party notices and licence references.

---

## 2. Bundled Fonts (Embedded via `readium-navigator:3.1.2`)

Solipage does not add any custom font files to `app/src/main/res/`. The following fonts are bundled inside `org.readium.kotlin-toolkit:readium-navigator:3.1.2`:

### 2.1 AccessibleDfA (`assets/readium/readium-css/fonts/AccessibleDfA.otf`)
- **Licence:** SIL Open Font License, Version 1.1 (`OFL-1.1`)
- **Copyright:** `Copyright (c) Orange 2015, www.orange.com`
- **Reserved Font Name:** `Accessible-Dfa`
- **Source evidence:** `assets/readium/readium-css/fonts/LICENSE-AccessibleDfa` inside `readium-navigator-3.1.2.aar`.
- **Full licence text:** See Section 3.4 below.

### 2.2 iA Writer Duospace (`assets/readium/readium-css/fonts/iAWriterDuospace-Regular.ttf`)
- **Licence:** SIL Open Font License, Version 1.1 (`OFL-1.1`) for the IBM Plex typeface, plus an Apache License 2.0 (`Apache-2.0`) notice for IBM Type Code as bundled in `LICENSE-IaWriterDuospace.md`.
- **Copyright:** `Copyright © 2017 IBM Corp.`
- **Reserved Font Name:** `"Plex"`
- **Source evidence:** `assets/readium/readium-css/fonts/LICENSE-IaWriterDuospace.md` inside `readium-navigator-3.1.2.aar`.
- **Full OFL 1.1 text:** See Section 3.4 below.

**Additional notice included verbatim from `LICENSE-IaWriterDuospace.md`:**
```text
# IBM Type Code

Copyright 2017 IBM
Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

### 2.3 OpenDyslexic Regular (`assets/readium/fonts/OpenDyslexic-Regular.otf`)
- **Bundled version:** `Version 2.001;PS 002.001;hotconv 1.0.88;makeotf.lib2.5.64775` (per OpenType `nameID=5`)
- **Licence:** Dual notice for the bundled v2.001 file — **Creative Commons Attribution 3.0 Unported (`CC-BY-3.0`)** for changes and additional glyphs by Abelardo Gonzalez, and the **Bitstream Vera Font License (`Bitstream-Vera`)** for the original Bitstream base fonts. *(Note: later upstream releases of OpenDyslexic moved to SIL OFL 1.1; the copy actually bundled inside `readium-navigator:3.1.2` is v2.001 and carries the CC-BY-3.0 / Bitstream notice below.)*
- **Source evidence:** Embedded OpenType `name` table (`nameID=0, 5, 9, 12, 13`) inside `readium-navigator-3.1.2.aar`, which contains no standalone licence file for this font.
- **Upstream reference:** https://opendyslexic.org/ · http://dyslexicfonts.com · https://creativecommons.org/licenses/by/3.0/

**Embedded notice from `OpenDyslexic-Regular.otf` (`nameID=0` / `nameID=13`):**
```text
Original Fonts are © Bitstream. OpenDyslexic changes and additional glyphs by
Abelardo Gonzalez are licensed under a Creative Commons Attribution 3.0
Unported License. Based on a work at http://dyslexicfonts.com. ♡2012 by
Abelardo Gonzalez. Copying is an act of love. Please copy.
Bitstream license available here: http://opendyslexic.org/legal/
```

**Bitstream Vera Font License (`Bitstream-Vera`, verified from official SPDX licence text `https://raw.githubusercontent.com/spdx/license-list-data/main/text/Bitstream-Vera.txt`):**
```text
Copyright (c) 2003 by Bitstream, Inc. All Rights Reserved. Bitstream Vera is a
trademark of Bitstream, Inc.

Permission is hereby granted, free of charge, to any person obtaining a copy of
the fonts accompanying this license ("Fonts") and associated documentation files
(the "Font Software"), to reproduce and distribute the Font Software, including
without limitation the rights to use, copy, merge, publish, distribute, and/or
sell copies of the Font Software, and to permit persons to whom the Font Software
is furnished to do so, subject to the following conditions:

The above copyright and trademark notices and this permission notice shall be
included in all copies of one or more of the Font Software typefaces.

The Font Software may be modified, altered, or added to, and in particular the
designs of glyphs or characters in the Fonts may be modified and additional
glyphs or characters may be added to the Fonts, only if the fonts are renamed to
names not containing either the words "Bitstream" or the word "Vera".

This License becomes null and void to the extent applicable to Fonts or Font
Software that has been modified and is distributed under the "Bitstream Vera"
names.

The Font Software may be sold as part of a larger software package but no copy
of one or more of the Font Software typefaces may be sold by itself.

THE FONT SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO ANY WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT OF COPYRIGHT, PATENT,
TRADEMARK, OR OTHER RIGHT. IN NO EVENT SHALL BITSTREAM OR THE GNOME FOUNDATION
BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, INCLUDING ANY GENERAL,
SPECIAL, INDIRECT, INCIDENTAL, OR CONSEQUENTIAL DAMAGES, WHETHER IN AN ACTION OF
CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF THE USE OR INABILITY TO USE
THE FONT SOFTWARE OR FROM OTHER DEALINGS IN THE FONT SOFTWARE.

Except as contained in this notice, the names of Gnome, the Gnome Foundation,
and Bitstream Inc., shall not be used in advertising or otherwise to promote the
sale, use or other dealings in this Font Software without prior written
authorization from the Gnome Foundation or Bitstream Inc., respectively. For
further information, contact: fonts at gnome dot org.
```

---

## 3. Licence Texts & Notices

### 3.1 MIT License (jsoup `1.18.1`)
```text
The MIT License

Copyright (c) 2009-2024 Jonathan Hedley <https://jsoup.org/>

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

### 3.2 BSD 3-Clause License (`BSD-3-Clause`)

Applies to **Readium Kotlin Toolkit `3.1.2`**, **Readium CSS `1.0.0-beta.3`**, and **`desugar_jdk_libs_configuration` `2.1.5`**.

```text
Copyright (c) 2016, the R8 project authors.
(For Readium Kotlin Toolkit & Readium CSS: Readium Foundation and contributors.
See upstream LICENSE files at https://github.com/readium/kotlin-toolkit and
https://github.com/readium/readium-css.)
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

* Redistributions of source code must retain the above copyright notice, this
  list of conditions and the following disclaimer.

* Redistributions in binary form must reproduce the above copyright notice,
  this list of conditions and the following disclaimer in the documentation
  and/or other materials provided with the distribution.

* Neither the name of Google Inc. (or the respective copyright holder) nor the
  names of its contributors may be used to endorse or promote products derived
  from this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
```

### 3.3 Apache License 2.0 (`Apache-2.0`)

Applies to AndroidX, Jetpack Compose, Material Icons Extended, Room, Navigation, Fragment, Lifecycle, Media3, WebKit, Kotlin, kotlinx libraries, Timber, Kotlin Koi, and the IBM Type Code notice noted in Section 2.2.

```text
Licensed under the Apache License, Version 2.0 (the "License");
you may not use these files except in compliance with the License.
You may obtain a copy of the License at

    https://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

### 3.4 SIL Open Font License, Version 1.1 (`OFL-1.1`)

Applies to **AccessibleDfA** (`Copyright (c) Orange 2015, www.orange.com`, Reserved Font Name `Accessible-Dfa`) and **iA Writer Duospace / IBM Plex** (`Copyright © 2017 IBM Corp.`, Reserved Font Name `"Plex"`).

```text
SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007
-----------------------------------------------------------

PREAMBLE
The goals of the Open Font License (OFL) are to stimulate worldwide
development of collaborative font projects, to support the font creation
efforts of academic and linguistic communities, and to provide a free and
open framework in which fonts may be shared and improved in partnership
with others.

The OFL allows the licensed fonts to be used, studied, modified and
redistributed freely as long as they are not sold by themselves. The
fonts, including any derivative works, can be bundled, embedded,
redistributed and/or sold with any software provided that any reserved
names are not used by derivative works. The fonts and derivatives,
however, cannot be released under any other type of license. The
requirement for fonts to remain under this license does not apply
to any document created using the fonts or their derivatives.

DEFINITIONS
"Font Software" refers to the set of files released by the Copyright
Holder(s) under this license and clearly marked as such. This may
include source files, build scripts and documentation.

"Reserved Font Name" refers to any names specified as such after the
copyright statement(s).

"Original Version" refers to the collection of Font Software components as
distributed by the Copyright Holder(s).

"Modified Version" refers to any derivative made by adding to, deleting,
or substituting -- in part or in whole -- any of the components of the
Original Version, by changing formats or by porting the Font Software to a
new environment.

"Author" refers to any designer, engineer, programmer, technical
writer or other person who contributed to the Font Software.

PERMISSION & CONDITIONS
Permission is hereby granted, free of charge, to any person obtaining
a copy of the Font Software, to use, study, copy, merge, embed, modify,
redistribute, and sell modified and unmodified copies of the Font
Software, subject to the following conditions:

1) Neither the Font Software nor any of its individual components,
in Original or Modified Versions, may be sold by itself.

2) Original or Modified Versions of the Font Software may be bundled,
redistributed and/or sold with any software, provided that each copy
contains the above copyright notice and this license. These can be
included either as stand-alone text files, human-readable headers or
in the appropriate machine-readable metadata fields within text or
binary files as long as those fields can be easily viewed by the user.

3) No Modified Version of the Font Software may use the Reserved Font
Name(s) unless explicit written permission is granted by the corresponding
Copyright Holder. This restriction only applies to the primary font name as
presented to the users.

4) The name(s) of the Copyright Holder(s) or the Author(s) of the Font
Software shall not be used to promote, endorse or advertise any
Modified Version, except to acknowledge the contribution(s) of the
Copyright Holder(s) and the Author(s) or with their explicit written
permission.

5) The Font Software, modified or unmodified, in part or in whole,
must be distributed entirely under this license, and must not be
distributed under any other license. The requirement for fonts to
remain under this license does not apply to any document created
using the Font Software.

TERMINATION
This license becomes null and void if any of the above conditions are
not met.

DISCLAIMER
THE FONT SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO ANY WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT
OF COPYRIGHT, PATENT, TRADEMARK, OR OTHER RIGHT. IN NO EVENT SHALL THE
COPYRIGHT HOLDER BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
INCLUDING ANY GENERAL, SPECIAL, INDIRECT, INCIDENTAL, OR CONSEQUENTIAL
DAMAGES, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
FROM, OUT OF THE USE OR INABILITY TO USE THE FONT SOFTWARE OR FROM
OTHER DEALINGS IN THE FONT SOFTWARE.
```

### 3.5 GPL v2.0 with Classpath Exception (`desugar_jdk_libs` `2.1.5`)

`com.android.tools:desugar_jdk_libs:2.1.5` is licensed under the **GNU General Public License, version 2, with the Classpath Exception** (`GPL-2.0-only WITH Classpath-exception-2.0`):
- Full licence & source: https://github.com/google/desugar_jdk_libs/blob/master/LICENSE
- Repository: https://github.com/google/desugar_jdk_libs

The Classpath Exception allows linking `desugar_jdk_libs` as an independent library into Solipage (an MIT-licensed application) without applying GPL terms to Solipage's own source code.

---

## 4. Test-Only Dependencies (Not Shipped in APK)

- `junit:junit:4.13.2` — Eclipse Public License 1.0 (`EPL-1.0`) — https://junit.org/junit4/
- `org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2` — Apache License 2.0 (`Apache-2.0`) — https://github.com/Kotlin/kotlinx.coroutines
