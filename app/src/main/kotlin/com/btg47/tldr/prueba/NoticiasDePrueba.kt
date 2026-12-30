package com.btg47.tldr.prueba

import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision

private val AI = Newsletter("ai", "AI")
private val Dev = Newsletter("dev", "Dev")
private val InfoSec = Newsletter("infosec", "InfoSec")

/** Las mismas noticias del prototipo, para ajustar el movimiento. Solo se ven con herramientas/telefono.sh. */
val NoticiasDePrueba = Revision(
    listOf(AI, Dev, InfoSec),
    listOf(
        Noticia(
            1, AI, "Deep Dives & Analysis", "14 min",
            "A Language Model Built by Hand",
            "A team of 200 AI agents running OpenAI's GPT-Ada wrote a 100-million-parameter language model by hand in 73 hours, with no training. The model predicts Wikipedia text better than common compression programs and aced its arithmetic tests.",
            "https://www.vals.ai/research/hand-built-language-model",
            imagen = "m2-alanguagemodel.jpg",
        ),
        Noticia(
            2, AI, "Deep Dives & Analysis", "2 min",
            "Laptop-sized open models match frontier 11 months later",
            "Open models that fit on a 48GB MacBook Pro catch up with leading AI systems in about 11 months on average. They come closest in coding and science reasoning and lag furthest on recalling facts.",
            "https://epoch.ai/data-insights/laptop-open-models-eci-gap",
            imagen = "m2-laptopsized.jpg",
        ),
        Noticia(
            3, AI, "Quick Links", "5 min",
            "Hardening neural networks for space",
            "Two Berkeley astronomers describe what happens to models where the hardware is hard to protect: a high-energy particle flips bits in memory and silently changes a model's weights and behavior.",
            "https://bair.berkeley.edu/blog/2026/12/22/hardening-intelligence/",
        ),
        Noticia(
            4, Dev, "Articles & Tutorials", "8 min",
            "Ruby 4.1 Is the Most Memory Efficient Version of Ruby",
            "Shopify's Ruby team reports that Ruby 4.1.0-preview2 uses 96MB on railsbench, saving 18.4MB over Ruby 4.0 and setting a memory record back to Ruby 1.8. The gains come from 12 finer GC slot sizes, smaller instruction sequences, and dynamic array-table hash sizing. Fixing forever-incrementing JIT counters also lets 96% of instruction sequences share copy-on-write memory across workers.",
            "https://railsatscale.com/2026-12-19-ruby-4-1-is-the-most-memory-efficient-version-of-ruby/",
            imagen = "m1-ruby41.jpg",
        ),
        Noticia(
            5, Dev, "Articles & Tutorials", "9 min",
            "Every Lovable preview now runs on OJ",
            "Lovable finished migrating every app preview from Vite to OJ, its open-source Rust-native dev server, which now builds Lovable itself. OJ embeds V8 and the Deno runtime in one binary, cutting a running app from six processes to two. During rollout, the team tracked how often its coding agent's vent tool flagged dev-server friction.",
            "https://lovable.dev/blog/every-preview-runs-on-oj",
            imagen = "m1-everylovable.jpg",
        ),
        Noticia(
            6, Dev, "Launches & Tools", "9 min",
            "Introducing @platformatic/fast-s3",
            "Platformatic released @platformatic/fast-s3, an undici-based S3 client for Node.js 22.19+ supporting all 115 operations from @aws-sdk/client-s3 with matching parameters and results. For small objects, it runs 6 to 8 times faster than the official AWS SDK and uses 5 to 8 times less CPU. At 1,000 requests per second, client CPU drops from 13% of a core to under 2.5%.",
            "https://blog.platformatic.dev/platformatic-fast-s3-nodejs-client",
            imagen = "m1-introducingplat.jpg",
        ),
        Noticia(
            7, InfoSec, "Attacks & Vulnerabilities", "4 min",
            "Dirty Wrap is the latest in a string of Linux kernel vulnerabilities",
            "Dirty Wrap (CVE-2026-145930, CVSS 7.8) lets local unprivileged users gain root. The kTLS page cache flaw dates to kernel 4.20 and allows escaping a default Docker container on Ubuntu 22.04 and 24.04. Debian and AlmaLinux have patches while Ubuntu remains affected. TuxCare reports exploit files on hosting servers since December 17.",
            "https://arstechnica.com/gadgets/2026/12/dirty-wrap-is-the-latest-in-a-string-of-linux-kernel-vulnerabilities/",
            imagen = "m0-dirtywrap.jpg",
        ),
        Noticia(
            8, InfoSec, "Attacks & Vulnerabilities", "2 min",
            "Apple Patches MobileBackup Zero-Day Flaw Exploited In Attacks",
            "Apple released security updates to fix a high-severity SQL injection vulnerability discovered by researchers from OpenAI and The Citizen Lab. The vulnerability in Apple's MobileBack system framework for creating, managing, and restoring system backups can be exploited by attackers to read and modify application data, bypass protection mechanisms, escalate privileges, and execute system commands.",
            "https://support.apple.com/en-us/100100",
            imagen = "m0-applepatches.jpg",
        ),
        Noticia(
            9, InfoSec, "Launches & Tools", "1 min",
            "Percival: Free Security Scanner for Vibe-Coded and AI-Built Apps",
            "Percival is a free, local security scanner that tests a private copy of an AI-built app for vulnerabilities. It can retest after a coding agent applies fixes. Scans don't need an account or API key, do not upload code, and use only GET, HEAD, and OPTIONS requests.",
            "https://percivalhq.dev",
            imagen = "m0-percival.jpg",
        ),
    ),
)

private val Diseno = Newsletter("design", "Design")

/** Con un newsletter que la app no conoce en lugar de InfoSec, para revisar el tema neutro. */
val NoticiasConNewsletterNuevo = Revision(
    listOf(AI, Dev, Diseno),
    listOf(AI, Dev).flatMap(NoticiasDePrueba::mazo) + listOf(
        Noticia(
            10, Diseno, "News & Trends", "4 min",
            "A field guide to calmer dashboards",
            "Ten teams share what they removed, not what they added, and how they measured whether people noticed.",
            "https://tldr.tech/design",
        ),
        Noticia(
            11, Diseno, "Launches & Tools", "Website",
            "Type Scale Explorer",
            "Compare type scales side by side with your own copy and export the tokens.",
            "https://tldr.tech/design",
        ),
    ),
)

/** Más de las que caben en la mesa: el globo se gira para alcanzarlas. */
val NoticiasDeOchoNewsletters = listOf("Design", "Founders", "Product", "Marketing", "Crypto")
    .map { Newsletter(it.lowercase(), it) }
    .let { nuevos ->
        Revision(
            NoticiasDePrueba.newsletters + nuevos,
            NoticiasDePrueba.newsletters.flatMap(NoticiasDePrueba::mazo) + nuevos.mapIndexed { i, suyo ->
                Noticia(20 + i, suyo, "Quick Links", "3 min", "What ${suyo.nombre} teams read this week", "A short list with one idea to try today.", "https://tldr.tech")
            },
        )
    }

/** Las del prototipo, para agregarlas a cualquiera de las anteriores. */
val EnEsperaDePrueba = listOf(
    EnEspera(
        Noticia(
            31, InfoSec, "Launches & Tools", "2 min",
            "GPT-6.2 Cyber Is Really Good at Make-Me-Root Exploit Chains",
            "OpenAI released GPT-6.2 Cyber to select Daybreak Red customers. It chained six vulnerabilities across kernel and userspace in an unnamed vendor's appliance firmware with the chain giving a remote attacker root without credentials.",
            "https://tldr.tech/infosec",
        ),
        dias = 1,
    ),
    EnEspera(
        Noticia(
            32, AI, "Headlines & Launches", "9 min",
            "China's Scrappy AI Industry Rewires for a World Without Nvidia Chips",
            "US export controls are forcing Chinese companies to adapt by doing more with less. The country's edge is in making technology run leaner and work harder. Chinese developers are redesigning models and training systems to run on domestic alternatives.",
            "https://tldr.tech/ai",
        ),
        dias = 2,
    ),
    EnEspera(
        Noticia(
            33, Dev, "Launches & Tools", "Website",
            "Aurora Silicon",
            "Aurora Silicon released its beta, bringing open-source Linux support to Apple Silicon Macs from M1 through M6 and the A18 Pro MacBook Neo. The installer supports Omarchy alongside Fedora, Arch Linux ARM, Debian, NixOS, and Ubuntu.",
            "https://tldr.tech/dev",
        ),
        dias = 3,
    ),
    EnEspera(
        Noticia(
            34, Dev, "Opinions & Advice", "12 min",
            "An agent-run software company",
            "Jaana Dogan simulated a nine-agent software company where technical lead agents could propose, build, and review projects alongside assigned product work. Across 44 releases, the agents shipped 29 developer tools but only 15 products.",
            "https://tldr.tech/dev",
        ),
        dias = 3,
    ),
    EnEspera(
        Noticia(
            35, AI, "Engineering & Research", "5 min",
            "OSS Scanner: early results and updates",
            "Anthropic's free, opt-in OSS Scanner has enrolled 594 open-source projects since October, and maintainers have patched 21,337 issues it reported.",
            "https://tldr.tech/ai",
        ),
        dias = 3,
    ),
)

/** También del prototipo, para que Guardado no se vea vacío. */
val GuardadasDePrueba = listOf(
    Noticia(
        41, Dev, "Opinions & Advice", "17 min",
        "I Audited 36 Apps Across 6 AI Coding Platforms. Which Held Up?",
        "An audit of 36 full-stack apps across Claude Code, Codex CLI, Cursor CLI, Lovable, Replit, and Base44 found zero one-shot apps safe to host. Even after each platform's built-in security check and a fix prompt, only 1 of 36 passed.",
        "https://tldr.tech/dev",
    ),
    Noticia(
        42, AI, "Deep Dives & Analysis", "12 min",
        "INTELLECT-5-mini: Automating Pretraining Research",
        "INTELLECT-5-mini is an 87-billion-parameter language model that Prime Intellect trained from scratch in five and a half days. AI agents ran many of the experiments, and one kept the training cluster running without human help.",
        "https://tldr.tech/ai",
    ),
    Noticia(
        43, InfoSec, "Attacks & Vulnerabilities", "2 min",
        "ClickDimensions Takes Platform Offline as Hackers Abuse App Secrets Across 18 Tenants",
        "Click, formerly ClickDimensions, has taken its platform offline. Huntress saw customer application secrets abused in 18 Microsoft 365 or Google Workspace tenants. Attackers used the secrets to get tokens for Dataverse, Azure Resource Manager, and Microsoft Graph.",
        "https://tldr.tech/infosec",
    ),
    Noticia(
        44, AI, "Quick Links", "7 min",
        "Mistral Discovery",
        "Mistral Discovery is a research team that uses open models to tackle hard problems in physics, math, and materials science.",
        "https://tldr.tech/ai",
    ),
)
