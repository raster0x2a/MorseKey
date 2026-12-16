# Third-party notices

## MeCab IPADIC

The kana-to-kanji dictionary in `app/src/main/assets/kana.mkd` is derived from
[MeCab IPADIC](https://github.com/taku910/mecab/tree/61b90ba6e669dc2d7d533d4a80d206f3b31d52b1/mecab-ipadic).
The compiler filters entries, adjusts word costs, and serializes readings, surface forms,
part-of-speech IDs and the connection cost matrix. The MeCab runtime is not bundled.

Copyright 2000, 2001, 2002, 2003 Nara Institute of Science and Technology.
All Rights Reserved.

The [original COPYING file](app/src/main/assets/IPADIC-COPYING.txt) contains the
NAIST and ICOT terms, including the warranty disclaimer. It accompanies the
dictionary in the APK and is accessible from the MorseKey settings screen.
Keep this notice with all redistributions of the dictionary.

## Gradle Wrapper

The launcher scripts and `gradle/wrapper/gradle-wrapper.jar` come from
[Gradle 8.11.1](https://github.com/gradle/gradle/tree/v8.11.1).
The wrapper is build tooling and is not shipped in the APK.
See the upstream [LICENSE](gradle/licenses/LICENSE) and [NOTICE](gradle/licenses/NOTICE).
