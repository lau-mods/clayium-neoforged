# Clayium NeoForge 移植仕様・開発ガイド

## 1. 目的と現状

Minecraft 1.7.10 向け Clayium `0.4.6.36.hotfix2` を Minecraft 1.21.1 / NeoForge に忠実に移植する。類似 MOD の新規実装ではなく、原版の機能、進行体系、ゲームバランス、アイテム、ブロック、機械、レシピ、GUI、外観を可能な限り維持する。

現状（移植開始時点）：

- `src/main/java/` と `src/main/resources/` は原版をデコンパイル・展開した状態。NeoForge 対応は未実装であり、以下の移植後仕様を実装済みとみなしてはならない。
- 原版取り込みの基準コミットは `035c53fc` (`wip: original source`)。
- `.tmp/clayium-0.4.6.36.hotfix2.jar` が原版 JAR。SHA-256 は `c16e35d241d46c290e07f5d0cfd35e498db79be33a374615782163ef0f5801f2`。
- `.tmp/clayium-0.4.6.36.hotfix2-decompiled/` に参照用のデコンパイル結果、`.tmp/clayium-0.4.6.36.hotfix2-bytecode.txt` に全439クラスの逆アセンブル結果がある。Java 356ファイル、リソース420ファイルが復元されている。
- 原版作者は `deb_rk`（`mcmod.info`）。原版は CC BY 4.0（https://www.curseforge.com/minecraft/mc-mods/clayium/license）。すでに `LICENCE` に記載している。

原版の JAR・バイトコード・コード・リソースを仕様調査の根拠とする。デコンパイル結果に疑義があればバイトコードと照合する。原版資料は変更せず、移植の進行に合わせて実装済み・未実装・意図的な対象外を区別して、第12節の作業ステップ表のみを更新する。

## 2. 対象環境

現在の設定は `gradle.properties` を正本とする。

| 項目 | 設定 |
|---|---|
| Minecraft | 1.21.1 |
| Java | 21 |
| NeoForge | 21.1.264 |
| JEI | 19.64.0.455 |
| Parchment | 1.21.1 / 2024.11.17 |
| mod ID | `clayium_neoforged` |
| package/group ID | `net.claustra01.clayium` |
| MOD バージョン | 0.0.1 |

NeoForge のビルド環境・Gradle wrapper・MOD metadata を整備する。既存の設定値を理由なく変更しない。Java パッケージと新規 resource namespace は設定に合わせて統一する。原版の `mcmod.info`、CoreMod 用 manifest 等は移植後に必要な MOD metadata へ置き換える。

## 3. 外部依存と移植範囲

移植版の必須 MOD 依存は NeoForge のみ、JEI は任意依存とする。JEI 未導入時にも本体が正常に動作し、専用サーバーに JEI やクライアント専用クラスを要求しない。

| 原版の依存・連携 | 移植方針 |
|---|---|
| Redstone Flux API (`cofh.api.energy`) | NeoForge FE に置き換える。同梱 API は削除する |
| NEI | JEI に置き換える |
| CodeChickenLib | 削除 |
| ForgeMultipart | 削除。通常の PAN ケーブルのみ移植する |
| IndustrialCraft 2 | レシピ連携、作物収穫連携を削除 |
| MineTweaker 3 / ZenScript | 連携を削除 |
| Inventory Tweaks | 一旦除外。同梱 API と注釈を削除し、将来対応とする |
| GregTech | 連携を削除。鉱石辞書統一ブラックリスト登録を含む |
| その他の外部 MOD 専用レシピ・互換処理 | 一旦除外し、将来対応とする |

JEI 以外の外部 MOD 固有の連携を追加実装しない。ただし、NeoForge の汎用 FE・アイテム・流体 Capability と標準タグを用いた一般的な相互運用性は維持する。旧 MOD の import、オプション、ロード順指定、呼び出し元なども整理し、使われなくなった依存を残さない。

## 4. 原版の仕様を維持するための原則

- 原版の挙動を優先し、実装方式は対象 Minecraft / NeoForge の API に適した構造へ変更する。移植と無関係な機能追加、難易度調整、バランス変更、簡略化は行わない。
- 素材・機械の Tier、解禁順序、CE の消費量・容量、速度、加工条件、確率、優先順位、例外、ワールド生成条件などを調査し維持する。内部単位・計算式・丸め方も確認する。
- 外部 MOD 連携以外の原版機能を網羅する。特に Clay Energy、各種加工機械、自動搬入・搬出、入出力方向、フィルター、オーバークロック、容量拡張、ストレージ・バッファ、PAN、レーザー、リアクター、範囲採掘・収集・操作、ガジェット、特殊ツール、ワールド生成を落とさない。
- Clay Energy（CE）は FE と混同せず、原版同様 `long` を用いる独立したエネルギーシステムとして実装する。
- 原版の不完全・未使用クラスや不具合は、参照関係と実際の挙動を確認して整理する。修正や除外が必要な場合は理由と影響を記録し、単に実装困難という理由で原版機能を削除しない。
- 旧ワールドの直接変換は本移植の完了条件に含めないが、新規 Registry ID とセーブデータの設計は一貫性・将来の互換性を考慮する。

## 5. Registry・メタデータの移行

旧アイテム／ブロック ID とメタデータを調査し、種類・状態・個体データの役割を分離する。

- 種類として独立したアイテム・素材・機械・ブロックにはそれぞれ固有の `snake_case` Registry ID を割り当てる。NeoForge の DeferredRegister を使用する。
- 向き・稼働状態・接続方向等の有限状態は BlockState、アイテム個体の可変データは Data Component、機械の内部状態は BlockEntity で管理する。
- 旧メタデータが種類と向きなど複数の意味を兼ねる場合は、ビット構成・条件を確認して適切に分離する。種類が異なるものを一つのアイテムへ押し込めたり、状態を別アイテムとして大量に登録したりしない。
- 原版の動的登録ループ、素材と形状の有効な組み合わせ、Tier 別機械、回路、ガジェット、フィルター、流体容器等のバリエーションを漏れなく調査する。原版の有効メタデータのみを対象とし、存在しない組み合わせを捏造しない。
- 旧 ID＋メタデータと新 Registry ID＋必要な状態／データの対応を一覧化し、原版から移植対象となる全登録について機械的に比較できるようにする。意図的な対象外と登録漏れを区別する。
- Registry ID は以降のレシピ、タグ、モデル、翻訳、セーブデータの共通基盤とする。公開後は不用意に変更しない。

## 6. DataGen とデータ駆動化

現代の Minecraft で JSON により定義可能な内容は Java によるランタイム登録ではなく、DataGen を用いて生成する。

| 対象 | 方針 |
|---|---|
| Item/Block Tag | 本体と共通素材を適切な namespace で定義する |
| BlockState / Item Model / Block Model | 旧メタデータ・テクスチャとの対応を維持し生成する |
| Recipe | バニラ式・独自加工レシピとも可能な範囲で JSON 化する |
| Loot Table | ドロップ・取得条件等を維持して生成する |
| 言語ファイル | 原版の日本語・英語の表示内容を可能な限り維持し生成する |
| World Generation | 対象バージョンのデータ駆動形式を使用する |

- DataGen 出力は `src/generated/resources/` に置き、通常のビルドに含める。生成器と生成済み resource を Git 管理し、同一入力で決定的に再生成できるようにする。`.cache` 等の生成補助ファイルは Git 管理外とする。
- Minecraft 1.21.1 の pack layout・JSON 形式を確認し、旧バージョンの形式をそのまま持ち込まない。
- 原版テクスチャは可能な限り再利用し、対応するモデル、ブロックステート、リソースパスを検証する。動的 GUI、特殊描画など JSON だけでは表現できない処理は Java で実装してよい。
- OreDictionary による素材の識別はタグへ移行する。Clayium 本体の素材・加工レシピを削除せず、外部 MOD 専用の互換レシピのみを除外する。登録順によって素材が欠けたり、生成器が任意 MOD の導入を要求したりしないようにする。

## 7. Clayium 独自レシピ

必要に応じて独自 RecipeType、RecipeSerializer、Codec / StreamCodec を実装し、独自加工レシピを RecipeManager・データパック経由で扱う。原版が持つ次の情報を欠落させない。

- 入力アイテム、タグ、数量、複数入力・複数出力、確率的出力。
- 必要 Tier、加工時間、CE 消費量、加工方式・特殊条件。
- レシピの照合・消費条件、数量、優先順位、重複時の挙動。

データの再読み込みやマルチプレイで整合するようにする。通常の Ingredient だけでは元の数量・特殊条件を表現できない場合は必要なデータ型を定義する。動的・特殊レシピを JSON だけで忠実に表現できない場合は、挙動を維持する適切な Java 実装を用いる。

原版のレシピを抽出して、新しい ID・タグ・JSON と比較できる検証を用意する。件数のみでなく入力、出力、数値、条件を比較し、外部 MOD 連携の除外を明示する。

## 8. PAN ケーブル

ForgeMultipart に依存しない原版の通常 PAN ケーブルのみを移植する。

- 6方向の接続、接続形状と描画、当たり判定、導通判定、PAN Core・PAN Adapter 等との接続を維持する。
- BlockState、VoxelShape、multipart モデル JSON 等を用いる。原版の `PANCable` の形状（`pipeWidth = 0.125F`、中心の幅 4/16 ブロック）と通常接続仕様を基準にする。
- ForgeMultipart 固有のマイクロブロック、カバー、同一座標への複数独立パーツ配置は移植対象外とする。旧 Multipart 分岐を残さない。
- 原版のワールド高さの固定条件は対象ワールドの実際の範囲に対応させる。

## 9. FE 連携

原版の RF 発電機を `IEnergyStorage` と `Capabilities.EnergyStorage.BLOCK` に置き換え、方向付き Capability として提供する。外部ストレージへの出力・隣接接続判定も Capability を用いる。

CE→FE の変換効率、発電量、出力上限、容量、出力方向、レッドストーン制御、オーバークロック等の原版仕様を維持する。FE の `int` と CE の `long` を混同せず、数値のオーバーフローや負値、シミュレーション呼び出しによる状態変更、エネルギーの重複生成・不正な方向への出力を防ぐ。接続方向やモジュール状態が変わった場合も適切に動作させる。

## 10. JEI 連携

原版の NEI 連携に相当するレシピ・用途表示を JEI に移植する。

- 各機械のレシピカテゴリ、入力・出力、必要 Tier、CE、加工時間、加工方式、特殊条件、対応機械を表示する。
- レシピ検索・用途検索、対応機械からの表示、GUI のレシピ表示・転送など原版の連携機能を可能な限り維持する。
- ゲーム内のレシピと JEI 表示の情報源を一致させる。JEI のために別のレシピ定義を重複管理しない。
- JEI 連携は独立したパッケージに置き、任意依存として扱う。共通・サーバー側コードから JEI やクライアント専用クラスを直接ロードしない。

## 11. API 移行・実装上の留意点

| 旧実装 | 移植先の例 |
|---|---|
| GameRegistry | DeferredRegister、対象バージョンの登録イベント |
| TileEntity | BlockEntity |
| IInventory | Item Handler Capability、Menu 等 |
| IFluidHandler | NeoForge Fluid Capability |
| ForgeDirection | Direction |
| ItemStack metadata / NBT | Registry ID・BlockState・Data Component |
| IIcon / GL11 | モデル JSON、現代の描画 API |
| SimpleNetworkWrapper | CustomPacketPayload 等 |
| CoreMod / ASM | 公開 API、イベント、必要最小限の Mixin |

- ゲームロジック・インベントリ・機械内部状態の正本をサーバー側に置く。GUI 同期、クライアント描画、入力処理を分離し、ネットワーク経由の操作はサーバー側で検証する。
- セーブと読み込み、チャンクのロード・アンロード、BlockEntity の同期、機械の破壊・交換時の内容物、アイテムや流体の移送、エネルギー保存を確認する。
- 旧バージョンの固定ワールド高度、整数ディメンション ID、メタデータ上限などの前提を対象 API に適した形に改める。Clayium 独自の意図された制約は維持する。
- 実際に使用されない旧 API・外部連携・サンプルクラスを参照確認の上で整理する。コンパイルだけを通すための仮実装、空実装、固定値、機能削除で完了を装わない。一時的に必要な未実装箇所は記録し、完了までに解消する。

## 12. 作業の進め方と Git 管理

依存関係を考慮して作業を分割し、適切に委任・統合する。同じファイルを複数エージェントが無秩序に編集しないよう担当範囲を明確にする。通常の実装上の判断は自律的に進め、問題が発生したら原因を調査・修正して継続する。

### 進捗管理と編集制限

- **移植作業中に `AGENTS.md` のうち編集してよい範囲は、直下の作業ステップ表（表の行）のみとする。** その他の本文・見出し・仕様・規約・完了条件はユーザーの明示的な指示がない限り変更しない。この制限は後述の共通開発ルールにおける `AGENTS.md` 更新規則に優先する。
- オーケストレーターは作業開始前に表を確認し、着手時・検証開始時・完了時・中断時に該当行の状態を更新する。再開時は表から現在位置と残作業を把握する。並行作業時は複数行を進行中にできる。
- 状態は `未着手`、`作業中`、`検証中`、`完了`、`保留` とし、現在進行している行には **▶** を付ける。作業開始前は次に着手する行を `未着手（次）` とする。
- `完了` は成果物とその工程の検証が完了した場合に限る。未確認事項・残作業・保留理由・実際の検証結果は備考に簡潔に記録する。既完了の工程に問題が見つかった場合は状態を戻す。
- 作業分割・行の追加や順序変更は依存関係に応じて表内で行ってよい。ただし本文の要求・対象範囲・完了条件を緩和したり、未完了項目を削除したりしない。詳細な調査資料や検証ログは `.tmp/` に保存する。
- ステップの進行と Git コミットの区切りを対応させ、進捗表の変更も適切な作業コミットに含める。

### 作業ステップ表

| Step | 作業内容 | 状態 | 完了条件・確認項目 | 備考 |
|---|---|---|---|---|
| 00 | 原版ソース・リソースの取り込み | 完了 | Java 356ファイル、リソース420ファイルを復元・配置し原版と照合 | 基準コミット `035c53fc` |
| 01 | 原版調査・移植対象の棚卸し | 完了 | 全 ID＋メタデータ、機能、レシピ、依存関係の比較用一覧を作成 | 全427ブロック・独立309アイテム・48 TileEntity・25加工カテゴリ・CRecipes 724文（本体566・外部158）・ClayWorkTable 16件・ChemicalMetalSeparator 19件を抽出し決定性・網羅性を検証 |
| 02 | NeoForge ビルド環境と起動基盤 | 完了 | Java 21、対象 NeoForge、wrapper、Gradle、MOD metadata、起動・登録基盤を整備 | Gradle 9.2.1・NeoForge 21.1.264・JEI optional・neoforge.mods.toml・テクスチャ再配置・登録基盤を整備し `./gradlew compileJava build --offline` 成功とJAR内metadataを確認 |
| 03 | 旧外部依存・不要な旧コードの整理 | 完了 | 第3節の方針に従い参照・ロード順・連携コードを整理し、必要な本体機能を維持 | 旧cofh/invtweaks/modsソースと一時除外設定を削除し、Tier・方向・数値整形・進行倍率基盤と単体テスト・旧依存ゼロ検証を整備 |
| 04 | 素材・アイテム・ブロック登録 | 完了 | 旧 ID＋メタデータと新 ID・状態の対応を確立し、全種類の登録漏れを検証 | 全427ブロック・独立309アイテム（計736アイテム）・272素材・25形状・DataComponent・CreativeTab・特殊VoxelShape/稼働&強化状態/ツール採掘仕様/ツールチップを登録し台帳1対1完全一致・SemanticParityTestを検証 |
| 05 | DataGen と基本リソース | 完了 | タグ、モデル、BlockState、言語、loot 等の生成基盤とテクスチャ対応を整備 | 2層オーバーレイ・半透明renderType・Buffer系インベントリ描画・流体カプセル着色・ClayOre専用ドロップ関数・EN/JA言語(各1,185キー)・タグ・DataGenを整備し、2回連続runData決定性一致(4,214 JSON)・全スクリプト・test・buildを確認 |
| 06 | Clay Energy 基盤 | 完了 | CE の型、容量、消費計算、保存、転送、関連する強化処理を移植 | long型CE・圧縮粘土消費・4x16bit同期分割・オーバークロック・容量拡張・CA共振/リアクター計算基盤と単体テストを整備しtest・build成功を確認 |
| 07 | 独自レシピと DataGen | 完了 | RecipeType・Serializer、数量・Tier・時間・CE・優先順位等を維持し、全対象レシピを生成・比較 | RecipeType/Serializer(ClayMachine 25カテゴリ・ClayWorkTable・ChemicalMetalSeparator)・動的レシピ4種・ConfigCondition・RecipeProviderを実装し1,394レシピ(本体機械947・作業台16・CMS 19重み合計488等)を検証、2回連続runData決定性一致・test・build成功を確認 |
| 08 | 機械・搬送・ストレージ基盤 | 完了 | BlockEntity、アイテム・流体搬送、方向設定、フィルター、機械稼働・保存処理を整備 | 9種BlockEntity(Buffer/Multitrack/FluidTranslator/Storage/Vacuum/MetalChest/Distributor/ClayInterface/RedstoneInterface)・12種フィルター・Cap登録・配管VoxelShape・自動搬入出・DataComponent/NBT永続化を整備し、2回連続runData決定性一致(4,229 JSON)・全30テスト・buildを確認 |
| 09 | 各種加工機械・補助機械 | 完了 | 原版の対象機械を Tier・レシピ・性能・制約を維持して移植 | 26種の加工・マルチブロック・CA・補助機械BlockEntity(Simple/Assembler/Centrifuge/ChemicalReactor/Separator/CA系3種/BlastFurnace/Reactor/CAReactor/LaserInterface/AutoClayCondenser/Solar&ClayFabricator/CobbleGen/SaltExtractor/WaterWheel/CreativeCE/AutoCrafter/AutoTrader/PANDuplicator/WorkTable/CraftingTable/QuartzCrucible/ChunkLoader)・Capability・ChunkTicket・NBT保存を実装し、全36テスト・verifyスクリプト・build成功を確認 |
| 10 | GUI・描画・ネットワーク | 完了 | メニュー、画面、操作・同期、特殊描画を移植し、クライアントとサーバーを分離 | 15種MenuType・11種Screen・3種CustomPacketPayload・6種BlockEntityRenderer・IOアイコン/Interface遠隔同期を実装し全41テスト・build成功を確認 |
| 11 | 特殊機能・ワールド生成 | 完了 | ガジェット、特殊ツール、レーザー、リアクター、範囲操作、ワールド生成等の未移植機能を解消 | レーザー・反射鏡・マーカー4種・範囲機械3種・ガジェット16種&ホルダー・特殊ツール・ClayShooter&投擲体2種・粘土樹&鉱脈DataGen(2回連続runData決定性一致・4,235 JSON)を実装し全46テスト・build成功を確認 |
| 12 | PAN ネットワーク | 完了 | 通常 PAN ケーブル、Core、Adapter 等を移植し、導通・描画・当たり判定を検証 | 通常PANケーブル(4/16)・IPANConductor導通・PANCore(13圧縮粘土10^1..10^13・CMS・禁止除外・反復コスト解決)・PANAdapter(1/2/4/8頁・加工機械/作業台/かまど3ファクトリ・レーザー&CAスケーリング)・PANDuplicator連携・GUI/CustomPacketPayloadを移植し全50テスト・verifyスクリプト・build成功を確認 |
| 13 | FE 連携 | 完了 | RF 発電機を FE に置換し、変換量・制御・容量・出力方向を検証 | FEGeneratorSpecs・FEGeneratorBlock・FEGeneratorBlockEntity・方向付きIEnergyStorage Capability・自動搬出/上限クランプ・simulate非破壊・赤石出力停止・オーバークロック倍率計算・FEGeneratorMenu(24short同期)/Screen・ツールチップ・パイプ接続判定を移植し、全56テスト(FEIntegrationTest 6件含む)・DataGen/レシピ検証・build成功を確認 |
| 14 | JEI 連携 | 完了 | 原版 NEI 相当のレシピ表示・検索・GUI 連携を移植し、未導入時も正常動作 | ClayiumJeiPlugin・32カテゴリ(25機械+CMS+WorkTable+5説明)・Smelter倍率&原版ソート・確率順展開・触媒・GUIクリック領域・3種TransferInfo・動的特殊クラフト表示・カプセルIFluidHandlerItem&FluidTransferMachine動的レシピ整合を実装し、JEI非依存隔離・全61テスト・build成功を確認 |
| 15 | 原版との比較・全体検証 | 完了 | 第13節の完了条件をすべて確認し、未移植・未検証事項を解消 | FullPortIntegrityTest追加・全64テスト(14クラス)・2回連続runData決定性一致(4,235 JSON)・全427ブロック/独立309アイテム/44種BE・全EntityBlock整合(原版未使用TileFluidTab除外)/20種MenuType/1,394レシピ/EN・JA各1,184キー/モデル&テクスチャ整合・専用サーバー隔離・JEI任意依存&早期ロード安全性・compileJava/runData/buildとJAR検証を完了（実機GUI/マルチ手動操作のみCLI環境のため未確認） |

移植の区切りがよいタイミングで適度に Git コミットを作成する。論理的な変更ごとに分割し、可能な限りビルド可能な状態を維持する。既存の原版取り込みコミット `035c53fc` は基準として保持する。既存の無関係な変更をコミットに混ぜず、原版資料・ビルド生成物・実行環境をコミットしない。ユーザー指示なしにリモートへ push しない。

## 13. 検証と完了条件

作業段階ごとに必要な検証を行い、少なくとも以下を確認する。

- `./gradlew compileJava`、`./gradlew runData`、`./gradlew build` の成功。
- 旧 ID＋メタデータと新登録の差分、全レシピの入力・出力・条件・数値の差分。
- 全 JSON の構文、登録 ID・タグ・モデル・テクスチャ・レシピ・loot 等の参照整合性、DataGen の再現性。
- Clay Energy の数値・計算、各機械の動作・進行、保存・再読み込み、搬送、PAN、FE の仕様。
- 専用サーバー対応、JEI 導入時および未導入時の正常動作。

コンパイル・起動成功のみをもって完了とはしない。原版の対象機能・全登録・本体レシピ・進行・リソースが網羅的に維持され、JEI 以外の外部 MOD 固有の依存がなく、DataGen・ビルド・必要な検証が成功し、意図的な対象外や仕様差分が明確であることを移植の完了条件とする。実行できなかった検証は未確認として理由を記録する。

---

## 共通開発ルール

### 仕様書と正本

- 仕様ファイル名は大文字の `AGENTS.md` に統一し、小文字の `agents.md` は作らない。
- `AGENTS.md` は将来案ではなく現在維持すべき仕様を記録する。未実装事項を残す場合は、実装済みと混同しないよう状態を明記する。
- `AGENTS.md` は実装仕様も兼ね、意図を決める数値、ID、条件、例外、優先順位を保持する。同じ規則の反復は共通式や表へ畳むが、コードを読めば分かるという理由だけで仕様を削らない。
- `README.md` は利用者向けの名称、短い概要、配布先、build入口に絞り、実装仕様、作業履歴、長い使用例を重複掲載しない。
- ライセンスと第三者表示は各リポジトリrootの `LICENCE` 一つへ統合する。`LICENSE`、template license、別noticeファイルを追加しない。
- ユーザーに見える挙動、対応バージョン、依存関係、ID、登録内容、有効化条件、データ生成規則、検証手順を変更した場合は、同じ変更で `AGENTS.md` も更新する。ただし移植作業中は第12節の編集制限に従い、作業ステップ表のみを更新する。
- 現在値の正本は `gradle.properties`、Gradle設定、Mod metadata、実装コード、同梱dataとする。文書と食い違う場合は実物を確認する。移植作業中は仕様本文を追従編集せず、差分があれば第12節の作業ステップ表に記録する。
- バージョン番号や依存バージョンは、依頼または実装上の必要がない限り変更しない。

### 調査と互換実装

- Minecraft、loader、TFC、連携Modの仕様は、対象バージョンの公式ソース、依存ソース、または実際のJAR/dataを確認してから固定する。別バージョンの記憶だけでID、API、JSON形式を決めない。
- 連携は公開API、registry、tag、recipe・loot・worldgen等のdataを優先し、Mixin、accessor、reflectionは必要な対象へ狭く限定する。
- 必須・任意依存の区別とmetadata上のorderingを維持する。任意Modがない環境では、そのModのクラスを通常ロード経路から参照しない。
- クライアント専用クラスを共通・サーバー側から参照しない。登録、event、Mixinを変更する際は専用サーバーでのclass loadingを考慮する。
- 公開済みのregistry ID、resource namespace、config keyを変える場合は、ワールドとdata packの互換性を優先する。破壊的変更は明示された要件なしに行わない。
- 自Modのresourceは自Mod namespaceを基本とし、他Mod namespaceへ置くのはtag追加や同名上書きなど、意図した互換dataだけに限定する。

### ファイルと生成物

- 依存JAR、展開物、比較画像、解析・生成・検証スクリプトは各リポジトリ直下の `.tmp/` に置き、Git管理外にする。
- Git管理するscriptはGradle wrapper、build、CI等、clone直後の通常工程に必須なものだけに限定する。子 `AGENTS.md` が正式generatorとして明示したものを除き、補助scriptを `tools/` や `scripts/` としてcommitしない。
- 仕様と生成済みresourceを正本とし、`.tmp/` の補助scriptを唯一の仕様にしない。再生成時も同じ入力から決定的な結果になるよう検証する。
- JSONはBOMなしUTF-8で保存し、対象Minecraft版のpack layoutと形式に合わせる。
- `.gradle/`、`build/`、`run/`、`runs/`、IDE metadata、依存JAR、展開物を変更対象やcommitへ含めない。
- 各子ディレクトリは独立したGitリポジトリとして扱い、コマンドと差分確認は対象リポジトリ内で行う。既存の無関係な変更は編集しない。

### 実装と検証

- 変更前に既存の登録方法、命名、resource配置、生成scriptを確認し、同じ責務を重複実装しない。
- 変更範囲は依頼された挙動に絞り、無関係なformat変更、rename、依存更新、生成物の全面置換を混ぜない。
- 通常の途中確認は `./gradlew compileJava`、完了確認は `./gradlew build` を基本とする。wrapperに実行権限がない場合は `sh gradlew ...` を使う。
- data変更時は全JSONの構文解析を行い、tag、recipe、loot、model、texture、生成scriptには内容に応じた整合性検査を追加する。
- optional連携、Mixin、client/server境界を変更した場合は、対象Modの有無と専用サーバーでの安全性を重点的に確認する。
- Minecraftクライアントの起動は通常の完了条件にせず、ランタイムでしか確認できない変更または明示依頼がある場合に行う。
- 実行できなかった検証は成功扱いにせず、理由と未確認範囲を作業報告へ残す。
