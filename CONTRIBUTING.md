# 開発ガイド

## ビルドの確認

[ビルド環境](README.md#ビルドとテスト) を準備し、リポジトリのルートで次のコマンドを実行します。

```sh
sha256sum --check tools/checksums.sha256
./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleRelease
```

`assembleRelease` は未署名の APK を生成します。実機での開発には `installDebug` を使います。

## 実装とテスト

[アプリ本体](app/src/main/java/jp/morsekey/ime) と [テスト](app/src/test/java/jp/morsekey/ime) は機能ごとに分かれています。

| 主なクラス | 役割 | 関連テスト |
| --- | --- | --- |
| Morse | 符号表、入力途中の判定、濁点・小書き処理 | MorseTest |
| Romaji | ローマ字からかなへの逐次変換 | RomajiTest |
| Board、MorseService | キー描画、長押し、確定タイマー、入力先との連携 | BoardTest、ConversionTest |
| Composition、KanaConverter、Dictionary | 読みの保持、変換候補の選択、辞書の検索 | ConversionTest |
| Setup、Options | 初期設定画面、入力モードと設定の保存 | ConversionTest |

画面と入力接続のテストには Robolectric を使います。入力処理の変更時は、入力欄の切り替え、削除、未確定のままキーボードを閉じた場合の動作も確認します。Java の整形には google-java-format の標準スタイルを使用します。

## 変換辞書の再生成

通常のビルドでは再生成は不要です。辞書の更新には Python 3 と MeCab IPADIC の CSV、接続コスト表、使用許諾文が必要です。次の手順は同梱版の元データを一時ディレクトリに取得します。生成先は `app/src/main/assets/` です。

```sh
set -eu
rev=61b90ba6e669dc2d7d533d4a80d206f3b31d52b1
work=$(mktemp -d)
curl -fsSL "https://codeload.github.com/taku910/mecab/tar.gz/$rev" -o "$work/mecab.tar.gz"
echo "7ad44f987ae0b7fd345c72a4b67e14dbe0f4bd1669d247a8aaeb0f15218a3fd1  $work/mecab.tar.gz" | sha256sum -c -
tar -xzf "$work/mecab.tar.gz" -C "$work" --strip-components=2 "mecab-$rev/mecab-ipadic"
python3 tools/build_dictionary.py "$work"
sha256sum --check tools/checksums.sha256
```

辞書を変更する場合は、元データのリビジョン、生成手順、[配布条件](THIRD_PARTY_NOTICES.md)、チェックサムを合わせて確認します。使用許諾文は元ファイルのバイト列を保ちます。

## 不具合報告とプルリクエスト

- 不具合報告には Android バージョン、入力方式、再現に使った符号列、期待した結果と実際の結果を記載します。例文には架空のデータを使います。
- 修正には可能な限り再現テストを追加します。画面変更には個人情報を含まない比較画像があると確認しやすくなります。
- 署名鍵、認証情報、端末のログ、実際の入力内容を含む画像は添付しないでください。
