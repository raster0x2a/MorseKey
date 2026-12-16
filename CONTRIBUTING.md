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

## 配布版の作成

公式リポジトリの [Release APK](.github/workflows/release.yml) は、`vX.Y.Z` タグの push、または `main` での手動実行に対応します。`app/build.gradle` のバージョンを変更し、件名を `Release vX.Y.Z` として `main` に直接 push した場合も、同じワークフローがタグとリリースを作成します。いずれか一つの方法を使います。

1. `versionCode` を増やし、`versionName` を更新します。リリースノートは `release-notes/X.Y.Z.md` に記載します。
2. 変更内容とテスト結果を確認し、配布するコミットを指定してワークフローを実行します。
3. 公開後にワークフローが APK とチェックサムを再取得し、署名証明書とファイルの一致を確認します。

署名には GitHub Actions のリポジトリシークレット `MORSEKEY_KEYSTORE_BASE64`（PKCS12 の Base64 表現）と `MORSEKEY_KEYSTORE_PASSWORD` を使用します。鍵のエイリアスは `morsekey` です。署名証明書の SHA-256 が [公開値](tools/release-certificate.sha256) と異なる場合、公開処理は停止します。通常のプルリクエストのテストでは署名鍵を使用しません。
