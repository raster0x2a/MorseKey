<h1 align="center">
  <img src="docs/images/morsekey.png" alt="" width="88" height="88"><br>
  MorseKey
</h1>

<p align="center">
  <a href="https://github.com/raster0x2a/MorseKey/releases/latest"><strong>最新版の APK をダウンロード</strong></a>
  · Android 8.0 以降
</p>

和文・欧文モールスを入力できる Android 用キーボードです。中央の「ツー」と「トン」で符号を打ち、和文ではかなを、欧文では英数字やローマ字経由の日本語を入力できます。かな漢字変換は端末内で動作します。

Offline Morse code keyboard for Android 8.0+ with Wabun, International Morse, romaji input and Japanese conversion.

<p align="center">
  <img src="docs/images/nihon.gif" width="440" alt="左下の和文をタップし、ABC を長押ししてローマ字入力に切り替え、NIHON を一文字ずつ確定して候補の「日本」を選ぶ操作">
</p>

<p align="center">
  <strong>NIHON → にほん → 日本</strong><br>
  手動確定モードでの入力例。白い丸はタップ位置、上段は打鍵ガイドです。
</p>

<details>
<summary>キーボードと符号一覧を静止画で見る</summary>

| 和文入力 | 符号一覧 | 欧文から日本語変換 |
| :---: | :---: | :---: |
| ![左にツー、右にトンを配置したキーボード](docs/images/main.png) | ![和文モールスの五十音表](docs/images/chart.png) | ![ローマ字の読みから候補を選ぶ画面](docs/images/roman-word.png) |

</details>

## 使い始める

1. [最新リリース](https://github.com/raster0x2a/MorseKey/releases/latest) の **Assets** から拡張子が `.apk` のファイルをダウンロードし、端末で開いてインストールします。
2. MorseKey を開き、**MorseKey を有効にする** から Android の設定で有効にします。
3. アプリに戻って **MorseKey を選択する** を押し、キーボードを切り替えます。
4. 「試し打ち」欄でトン、ツーの順に打ちます。初期設定では最後の打鍵から 850 ms 後に「イ」が入力されます。「確定」を押すと待ち時間を省けます。

> [!NOTE]
> 初回公開版 v1.2.1 から配布用の署名鍵を使用しています。署名が異なる開発版から移行する場合は、設定を控えてから開発版をアンインストールしてください。アンインストールすると設定が消去されます。

### 配布ファイルの確認

各リリースには APK と同名の `.sha256` ファイルが付属します。両方を同じディレクトリに保存し、次のコマンドで内容を確認できます。ファイル名は取得したバージョンに合わせます。

```sh
sha256sum -c MorseKey-1.2.1.apk.sha256
apksigner verify --print-certs MorseKey-1.2.1.apk
```

署名証明書の SHA-256 は [公開フィンガープリント](tools/release-certificate.sha256) と照合できます。

## 欧文モールスで「日本」と入力する

左下の「和文」をタップして「欧文」に切り替えます。右側の「ABC」または「abc」を長押しして「Rあ」にします。

| N | I | H | O | N |
| :---: | :---: | :---: | :---: | :---: |
| －・ | ・・ | ・・・・ | －－－ | －・ |

英字ごとに「確定」を押すか、自動確定を待ちます。5 文字打つと「にほん」と表示されます。候補欄の「日本」をタップするか、「変換」で候補を選び「確定」を押します。自動変換のプレビュー中に削除を 1 回押すと元の読みに戻せます。

## 主な操作

| キー | タップ | 長押し |
| --- | --- | --- |
| 左下の和文／欧文 | 入力方式を切り替える | ツーとトンの左右を入れ替える |
| 左の一覧 | 符号表を開く・閉じる | 押している間だけ表示する |
| 右の文字種（和文） | ア／あを切り替える | 直前の「つ」「や」などを小書きにする |
| 右の文字種（欧文） | ABC／abc または Rあ／Rアを切り替える | 英字入力とローマ字入力を切り替える |
| 確定 | 符号または変換候補を確定する | 未確定の符号をすべて消す |
| 変換 | 次の候補に進む | 空白を入力する |
| 左右の矢印・削除 | カーソル移動・削除 | 連続操作する |

左上の地球儀から他のキーボードに切り替えられます。和文の濁点は「・・」、半濁点は「・・－－・」です。清音を確定してから続けて打ちます。

設定画面では **モールス 1 文字の自動確定** と **かなの自動変換** の待ち時間を個別に調整できます。自動確定のスライダーを左端にすると手動確定になります。かな漢字変換は固定辞書を使うため、新語や固有名詞が候補に出ない場合があります。

## プライバシー

MorseKey はネットワーク権限を要求せず、入力履歴や学習辞書を保存しません。端末に保存するのはキー配置、入力モード、待ち時間などの設定です。文字の修正には入力先が提供するカーソル周辺のテキストや選択状態を使います。パスワード、メールアドレス、URI として指定された入力欄では辞書変換とローマ字変換を無効にします。

## ビルドとテスト

JDK 17 または 21 と Android SDK（Platform 35、Build Tools 35.0.0）を用意し、SDK の場所を環境変数 `ANDROID_HOME` または `local.properties` の `sdk.dir` で指定します。初回は Gradle と依存ライブラリの取得にネットワーク接続が必要です。変換辞書は同梱されています。

```sh
git clone https://github.com/raster0x2a/MorseKey.git
cd MorseKey
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Windows では `gradlew.bat` を使います。デバッグ用 APK は `app/build/outputs/apk/debug/app-debug.apk` に生成されます。USB デバッグを有効にした開発端末には `./gradlew :app:installDebug` でインストールできます。

テストの構成や辞書の再生成方法は [開発ガイド](CONTRIBUTING.md) にまとめています。

## ライセンス

MorseKey の独自コードとドキュメントは [MIT License](LICENSE) で公開しています。変換辞書と Gradle Wrapper の著作権表示・配布条件は [第三者ライセンス](THIRD_PARTY_NOTICES.md) を参照してください。
