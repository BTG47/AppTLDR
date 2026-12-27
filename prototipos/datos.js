// Noticias reales de las ediciones del 2026-12-23, sin links de rastreo. nl: newsletter; sin img se usa el respaldo.
const NOTICIAS=[
 {nl:'ai',sec:'Deep Dives & Analysis',et:'14 min',img:'img/m2-alanguagemodel.jpg',t:'A Language Model Built by Hand',
  r:"A team of 200 AI agents running OpenAI's GPT-Ada wrote a 100-million-parameter language model by hand in 73 hours, with no training. The model predicts Wikipedia text better than common compression programs and aced its arithmetic tests."},
 {nl:'ai',sec:'Deep Dives & Analysis',et:'2 min',img:'img/m2-laptopsized.jpg',t:'Laptop-sized open models match frontier 11 months later',
  r:'Open models that fit on a 48GB MacBook Pro catch up with leading AI systems in about 11 months on average. They come closest in coding and science reasoning and lag furthest on recalling facts.'},
 {nl:'ai',sec:'Quick Links',et:'5 min',t:'Hardening neural networks for space',
  r:"Two Berkeley astronomers describe what happens to models where the hardware is hard to protect: a high-energy particle flips bits in memory and silently changes a model's weights and behavior."},
 {nl:'dev',sec:'Articles & Tutorials',et:'8 min',img:'img/m1-ruby41.jpg',t:'Ruby 4.1 Is the Most Memory Efficient Version of Ruby',
  r:"Shopify's Ruby team reports that Ruby 4.1.0-preview2 uses 96MB on railsbench, saving 18.4MB over Ruby 4.0 and setting a memory record back to Ruby 1.8. The gains come from 12 finer GC slot sizes, smaller instruction sequences, and dynamic array-table hash sizing. Fixing forever-incrementing JIT counters also lets 96% of instruction sequences share copy-on-write memory across workers."},
 {nl:'dev',sec:'Articles & Tutorials',et:'9 min',img:'img/m1-everylovable.jpg',t:'Every Lovable preview now runs on OJ',
  r:"Lovable finished migrating every app preview from Vite to OJ, its open-source Rust-native dev server, which now builds Lovable itself. OJ embeds V8 and the Deno runtime in one binary, cutting a running app from six processes to two. During rollout, the team tracked how often its coding agent's vent tool flagged dev-server friction."},
 {nl:'dev',sec:'Launches & Tools',et:'9 min',img:'img/m1-introducingplat.jpg',t:'Introducing @platformatic/fast-s3',
  r:'Platformatic released @platformatic/fast-s3, an undici-based S3 client for Node.js 22.19+ supporting all 115 operations from @aws-sdk/client-s3 with matching parameters and results. For small objects, it runs 6 to 8 times faster than the official AWS SDK and uses 5 to 8 times less CPU. At 1,000 requests per second, client CPU drops from 13% of a core to under 2.5%.'},
 {nl:'sec',sec:'Attacks & Vulnerabilities',et:'4 min',img:'img/m0-dirtywrap.jpg',t:'Dirty Wrap is the latest in a string of Linux kernel vulnerabilities',
  r:'Dirty Wrap (CVE-2026-145930, CVSS 7.8) lets local unprivileged users gain root. The kTLS page cache flaw dates to kernel 4.20 and allows escaping a default Docker container on Ubuntu 22.04 and 24.04. Debian and AlmaLinux have patches while Ubuntu remains affected. TuxCare reports exploit files on hosting servers since December 17.'},
 {nl:'sec',sec:'Attacks & Vulnerabilities',et:'2 min',img:'img/m0-applepatches.jpg',t:'Apple Patches MobileBackup Zero-Day Flaw Exploited In Attacks',
  r:"Apple released security updates to fix a high-severity SQL injection vulnerability discovered by researchers from OpenAI and The Citizen Lab. The vulnerability in Apple's MobileBack system framework for creating, managing, and restoring system backups can be exploited by attackers to read and modify application data, bypass protection mechanisms, escalate privileges, and execute system commands."},
 {nl:'sec',sec:'Launches & Tools',et:'1 min',img:'img/m0-percival.jpg',t:'Percival: Free Security Scanner for Vibe-Coded and AI-Built Apps',
  r:"Percival is a free, local security scanner that tests a private copy of an AI-built app for vulnerabilities. It can retest after a coding agent applies fixes. Scans don't need an account or API key, do not upload code, and use only GET, HEAD, and OPTIONS requests."}];
// Guardadas de otros días, la más reciente primero
const GUARDADAS=[
 {nl:'dev',sec:'Opinions & Advice',et:'17 min',t:'I Audited 36 Apps Across 6 AI Coding Platforms. Which Held Up?',
  r:"An audit of 36 full-stack apps across Claude Code, Codex CLI, Cursor CLI, Lovable, Replit, and Base44 found zero one-shot apps safe to host. Even after each platform's built-in security check and a fix prompt, only 1 of 36 passed."},
 {nl:'ai',sec:'Deep Dives & Analysis',et:'12 min',t:'INTELLECT-5-mini: Automating Pretraining Research',
  r:'INTELLECT-5-mini is an 87-billion-parameter language model that Prime Intellect trained from scratch in five and a half days. AI agents ran many of the experiments, and one kept the training cluster running without human help.'},
 {nl:'sec',sec:'Attacks & Vulnerabilities',et:'2 min',t:'ClickDimensions Takes Platform Offline as Hackers Abuse App Secrets Across 18 Tenants',
  r:'Click, formerly ClickDimensions, has taken its platform offline. Huntress saw customer application secrets abused in 18 Microsoft 365 or Google Workspace tenants. Attackers used the secrets to get tokens for Dataverse, Azure Resource Manager, and Microsoft Graph.'},
 {nl:'ai',sec:'Quick Links',et:'7 min',t:'Mistral Discovery',
  r:'Mistral Discovery is a research team that uses open models to tackle hard problems in physics, math, and materials science.'}];
// Sin decidir, de ediciones anteriores. dias: los que faltan para que caduque, de menos a más
const EN_ESPERA=[
 {nl:'sec',dias:1,sec:'Launches & Tools',et:'2 min',t:'GPT-6.2 Cyber Is Really Good at Make-Me-Root Exploit Chains',
  r:"OpenAI released GPT-6.2 Cyber to select Daybreak Red customers. It chained six vulnerabilities across kernel and userspace in an unnamed vendor's appliance firmware with the chain giving a remote attacker root without credentials."},
 {nl:'ai',dias:2,sec:'Headlines & Launches',et:'9 min',t:"China's Scrappy AI Industry Rewires for a World Without Nvidia Chips",
  r:"US export controls are forcing Chinese companies to adapt by doing more with less. The country's edge is in making technology run leaner and work harder. Chinese developers are redesigning models and training systems to run on domestic alternatives."},
 {nl:'dev',dias:4,sec:'Launches & Tools',et:'Website',t:'Aurora Silicon',
  r:'Aurora Silicon released its beta, bringing open-source Linux support to Apple Silicon Macs from M1 through M6 and the A18 Pro MacBook Neo. The installer supports Omarchy alongside Fedora, Arch Linux ARM, Debian, NixOS, and Ubuntu.'},
 {nl:'dev',dias:5,sec:'Opinions & Advice',et:'12 min',t:'An agent-run software company',
  r:'Jaana Dogan simulated a nine-agent software company where technical lead agents could propose, build, and review projects alongside assigned product work. Across 44 releases, the agents shipped 29 developer tools but only 15 products.'},
 {nl:'ai',dias:6,sec:'Engineering & Research',et:'5 min',t:'OSS Scanner: early results and updates',
  r:"Anthropic's free, opt-in OSS Scanner has enrolled 594 open-source projects since October, and maintainers have patched 21,337 issues it reported."}];
// Ficticias: patrocinios (pat) y newsletters que la app aún no conoce, para probar la mesa con más de tres
const PATROCINIOS=[
 {nl:'ai',pat:true,sec:'',et:'',t:'Ship agents faster with Acme Cloud',r:'Acme Cloud runs your agents next to your data, with logs, budgets and rollbacks included. Start with a free project and invite your team when you are ready.'},
 {nl:'dev',pat:true,sec:'Launches & Tools',et:'',t:'Acme Tests finds flaky suites before your team does',r:'Connect your repository and get a ranked list of the tests that waste the most time, with a suggested fix for each one.'}];
const OTROS={des:'Design',fou:'Founders',pro:'Product',mar:'Marketing',cry:'Crypto'},DE_OTROS=[
 {nl:'des',sec:'News & Trends',et:'4 min',t:'A field guide to calmer dashboards',r:'Ten teams share what they removed, not what they added, and how they measured whether people noticed.'},
 {nl:'des',sec:'Launches & Tools',et:'Website',t:'Type Scale Explorer',r:'Compare type scales side by side with your own copy and export the tokens.'},
 {nl:'fou',sec:'Headlines & Trends',et:'6 min',t:'Why small teams are keeping prices public',r:'Founders explain how a public price list changed their sales calls and what they would do differently.'},
 // Ficticias: solo para probar la mesa con muchos newsletters
 {nl:'pro',sec:'Articles & Tutorials',et:'5 min',t:'Shipping less, on purpose',r:'A product team describes how it cut its roadmap in half and what it learned from the features nobody missed.'},
 {nl:'mar',sec:'Strategies & Tactics',et:'3 min',t:'The quiet return of the plain email',r:'Short messages without images kept more readers in a small experiment with three lists.'},
 {nl:'cry',sec:'Markets & Business',et:'4 min',t:'A plain guide to wallet recovery',r:'What to write down, where to keep it and which services can really help if a key is lost.'}];
