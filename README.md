# 🇧🇷🧩 Patches for Brazilian apps

**English:** Patches for Brazilian Android and Android TV apps, for use with
[Morphe](https://morphe.software). An independent project, not affiliated with or
endorsed by the Morphe project or by the apps' publishers. **The rest of this page is in
Brazilian Portuguese, the language of the apps' users.**

Patches para aplicativos brasileiros de Android e Android TV, para usar com o
[Morphe](https://morphe.software). Este é um projeto independente, sem vínculo com o
projeto Morphe nem com as empresas donas dos apps.

## ❓ O que faz

Os patches tiram do app o que não serve para assistir: anúncios, rastreamento e recursos
sem relação com a programação. Eles não liberam conteúdo pago nem burlam a proteção dos
vídeos.

Apps suportados até agora:

- Globoplay (Android TV)

## 📺 Globoplay (Android TV)

- **Remover anúncios** — remove os anúncios que o Globoplay mostra: antes e durante os
  vídeos, ao pausar e em banners e outros espaços de propaganda no app. Os comerciais
  que fazem parte da programação ao vivo continuam aparecendo.
- **Impedir anúncios inseridos ao vivo** — impede que anúncios personalizados sejam
  inseridos nos canais ao vivo. Desative se algum canal ao vivo parar de funcionar.
- **Bloquear rastreamento e relatórios de uso** — impede que o app informe o que você
  assiste, como você usa o aplicativo e quando ele apresenta falhas.
- **Escolher região** — escolhe qual afiliada regional da Globo você recebe, com o canal
  local, as notícias e a programação dela.
- **Instalar uma cópia do Globoplay** — instala o app modificado como um aplicativo
  separado, ao lado do oficial. O login com Google e outros serviços do Google podem não
  funcionar na cópia.
- **Desativar a proteção de tela** — desativa a proteção de tela do próprio Globoplay.
- **Ocultar enquetes** — esconde os painéis de enquete durante alguns programas.
- **Ocultar vitrines de produtos** — esconde os painéis de produtos à venda sobre o vídeo.
- **Inspecionar tráfego do app (para desenvolvedores)** — só para desenvolvedores.
  Permite que uma ferramenta de teste leia o tráfego de rede do app. Deixa o app menos
  seguro; não use no dia a dia.

## 🚀 Como usar

Clique no botão abaixo, ou adicione este repositório manualmente no Morphe Manager:
https://github.com/claviola/morphe-patches-brasil

<a href="https://morphe.software/add-source?github=claviola/morphe-patches-brasil">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

## 🩹 Lista de patches

<!-- PATCHES_START -->
> **[v1.0.0-dev.9](https://github.com/claviola/morphe-patches-brasil/releases/tag/v1.0.0-dev.9)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`dev`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**28 patches** across **4 apps**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Globoplay**](PATCHES.md#globoplay-comgloboglobotv) | 10 | `experimental 3.567.0` | [`com.globo.globotv`](https://play.google.com/store/apps/details?id=com.globo.globotv) |
| 2 | [**Globoplay (Android TV)**](PATCHES.md#globoplay-android-tv-comgloboglobotv) | 10 | `2.358.0`, `experimental 2.359.0` | [`com.globo.globotv`](https://play.google.com/store/apps/details?id=com.globo.globotv) |
| 3 | [**SBT+**](PATCHES.md#sbt-brcomsbtmais) | 5 | `experimental 1.8.27` | [`br.com.sbt.mais`](https://play.google.com/store/apps/details?id=br.com.sbt.mais) |
| 4 | [**SBT+ (Android TV)**](PATCHES.md#sbt-android-tv-brcomsbtmais) | 3 | `experimental 1.27.42` | [`br.com.sbt.mais`](https://play.google.com/store/apps/details?id=br.com.sbt.mais) |
<!-- PATCHES_END -->

## 🔧 Notas técnicas

Para desenvolvedores e curiosos. Esta seção pode usar termos técnicos.

### 🛠️ Compilação local

- Requer JDK 21, o Android SDK e um token do GitHub com o escopo `read:packages`
  (propriedades `gpr.user` / `gpr.key` do Gradle, ou as variáveis de ambiente
  `GITHUB_ACTOR` / `GITHUB_TOKEN`).
- Rode `./gradlew buildAndroid`
- O arquivo .mpp gerado fica em `patches/build/libs/patches-*.mpp`
- Aplique o .mpp com o [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop)
  como qualquer outro pacote de patches.

Veja a [documentação do Morphe](https://github.com/MorpheApp/morphe-documentation) para
mais informações.

### 🧑‍💻 Desenvolvimento

- Faça as mudanças no branch `dev` e faça merge para `main` (sem squash) para um release
  estável.
- Use mensagens de commit semânticas: `feat:`, `fix:`, `chore:`.
- Os releases são criados apenas pelo `release.yml`. Não edite arquivos gerados à mão:
  `patches-list.json`, `patches-bundle.json`, `PATCHES.md`, `CHANGELOG.md`.
- Cada app tem seu próprio pacote em `patches/src/main/kotlin/brasil/morphe/patches/<app>/`
  e suas notas em `docs/<app>/`.

## 📜 Licença

Estes patches estão sob a [GNU General Public License v3.0](LICENSE).
Veja o [NOTICE](NOTICE) para os termos de nomes herdados do projeto Morphe.
