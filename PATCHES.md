# Patches

> Generated from `patches-list.json` — **v1.0.0-dev.9** (`dev`) · **28 patches** across **4 apps** · back to [README](README.md)

---

## Globoplay (com.globo.globotv)

**Supported versions:** `experimental 3.567.0`

| Patch | Details |
|---|---|
| **Bloquear marketing por push e mensagens no app** | Bloqueia notificações e mensagens promocionais da Globo dentro do app. O app deixa de receber notificações por push, incluindo as que não são de marketing. |
| **Bloquear rastreamento e relatórios de uso** | Impede que o app informe o que você assiste, como você usa o aplicativo e quando ele apresenta falhas.<br><sub>Options: Bloquear medidores de audiência do player</sub> |
| **Escolher região** | Escolhe qual afiliada regional da Globo você recebe, com o canal local, as notícias e a programação dela, em vez da que a Globo escolheria pela sua conexão.<br><sub>Options: Afiliada regional</sub> |
| **Estatísticas do player (para desenvolvedores)** | Mostra o painel de estatísticas e/ou o indicador de latência durante a reprodução. Não há botão para desligar dentro do app. Desativado por padrão.<br><sub>Options: O que mostrar</sub> |
| **Impedir anúncios inseridos ao vivo** | Impede que anúncios personalizados sejam inseridos nos canais ao vivo. Os comerciais que fazem parte da transmissão de TV continuam aparecendo. Na cópia para celular, mantenha ativado para os canais ao vivo tocarem. Desative se algum canal ao vivo parar de funcionar. |
| **Inspecionar tráfego do app (para desenvolvedores)** | Só para desenvolvedores. Permite que uma ferramenta de teste leia o tráfego de rede do app. Deixa o app menos seguro; não use no dia a dia.<br><sub>Options: Certificado da ferramenta de teste (arquivo)</sub> |
| **Instalar uma cópia do Globoplay** | Instala o app modificado como um aplicativo separado, ao lado do oficial, com dados e login próprios. O nome continua "Globoplay". Na cópia não funcionam os serviços do Google que conferem o pacote e a assinatura do app: login com Google, compras pelo Google Play e Google Cast. Na TV, o login com conta Globo e a reprodução funcionam. No celular, os canais ao vivo só tocam na cópia com "Impedir anúncios inseridos ao vivo" ativado. |
| **Ocultar enquetes** | Esconde os painéis de enquete que aparecem durante alguns programas. |
| **Ocultar vitrines de produtos** | Esconde os painéis de produtos à venda que aparecem por cima do vídeo em alguns programas. |
| **Remover anúncios** | Remove os anúncios que o Globoplay mostra: antes e durante os vídeos, ao pausar e em banners e outros espaços de propaganda no app. Os comerciais que fazem parte da programação ao vivo continuam aparecendo. |

---

## Globoplay (Android TV) (com.globo.globotv)

**Supported versions:** `2.358.0` `experimental 2.359.0`

| Patch | Details |
|---|---|
| **Bloquear rastreamento e relatórios de uso** | Impede que o app informe o que você assiste, como você usa o aplicativo e quando ele apresenta falhas.<br><sub>Options: Bloquear medidores de audiência do player</sub> |
| **Desativar a proteção de tela** | Desativa a proteção de tela do próprio Globoplay e a busca de conteúdo para ela. |
| **Escolher região** | Escolhe qual afiliada regional da Globo você recebe, com o canal local, as notícias e a programação dela, em vez da que a Globo escolheria pela sua conexão.<br><sub>Options: Afiliada regional</sub> |
| **Impedir anúncios inseridos ao vivo** | Impede que anúncios personalizados sejam inseridos nos canais ao vivo. Os comerciais que fazem parte da transmissão de TV continuam aparecendo. Na cópia para celular, mantenha ativado para os canais ao vivo tocarem. Desative se algum canal ao vivo parar de funcionar. |
| **Inspecionar tráfego do app (para desenvolvedores)** | Só para desenvolvedores. Permite que uma ferramenta de teste leia o tráfego de rede do app. Deixa o app menos seguro; não use no dia a dia.<br><sub>Options: Certificado da ferramenta de teste (arquivo)</sub> |
| **Instalar uma cópia do Globoplay** | Instala o app modificado como um aplicativo separado, ao lado do oficial, com dados e login próprios. O nome continua "Globoplay". Na cópia não funcionam os serviços do Google que conferem o pacote e a assinatura do app: login com Google, compras pelo Google Play e Google Cast. Na TV, o login com conta Globo e a reprodução funcionam. No celular, os canais ao vivo só tocam na cópia com "Impedir anúncios inseridos ao vivo" ativado. |
| **Menu secreto de depuração do player (para desenvolvedores)** | Desativa a trava que esconde o menu de depuração do player. Com o patch, sequências de botões do controle remoto inspiradas no código Konami abrem o menu durante a reprodução. Desativado por padrão. |
| **Ocultar enquetes** | Esconde os painéis de enquete que aparecem durante alguns programas. |
| **Ocultar vitrines de produtos** | Esconde os painéis de produtos à venda que aparecem por cima do vídeo em alguns programas. |
| **Remover anúncios** | Remove os anúncios que o Globoplay mostra: antes e durante os vídeos, ao pausar e em banners e outros espaços de propaganda no app. Os comerciais que fazem parte da programação ao vivo continuam aparecendo. |

---

## SBT+ (br.com.sbt.mais)

**Supported versions:** `experimental 1.8.27`

| Patch | Details |
|---|---|
| **Bloquear notificações por push (celular)** | O app deixa de receber notificações por push, incluindo as promocionais e qualquer outra que o serviço envie. |
| **Bloquear telemetria e rastreadores (celular)** | Desativa o envio de dados de uso e erro: Firebase, Sentry, AppsFlyer, comScore e o plugin NPAW de analíticos de vídeo. |
| **Desativar compartilhamento P2P (celular)** | Impede que o app envie trechos do vídeo para outros usuários pela sua conexão durante a reprodução ao vivo. O vídeo continua vindo direto do servidor. |
| **Permitir versão modificada (celular)** | Desativa a verificação local de integridade do app (Pairip), que impede a execução de builds modificados. Sem este patch, qualquer build do SBT+ com patches fecha ao abrir. Não altera conteúdo, login nem streams; só permite que o app modificado execute. |
| **Remover anúncio de pausa nos vídeos (celular)** | Impede que um anúncio em tela cheia apareça ao pausar a reprodução de vídeos sob demanda. |

---

## SBT+ (Android TV) (br.com.sbt.mais)

**Supported versions:** `experimental 1.27.42`

| Patch | Details |
|---|---|
| **Bloquear analíticos (Android TV)** | Remove o rastreamento de uso do app: o provedor de analíticos da plataforma e o plugin NPAW que reporta a reprodução de vídeo. |
| **Desativar compartilhamento P2P (Android TV)** | Impede que o app compartilhe trechos do vídeo com outros usuários pela sua conexão. O vídeo continua vindo direto do servidor. |
| **Permitir versão modificada (Android TV)** | Desativa a verificação local de integridade do app (Pairip), que impede a execução de builds modificados. Sem este patch, qualquer build do SBT+ com patches fecha ao abrir. Não altera conteúdo, login nem streams; só permite que o app modificado execute. |

---
