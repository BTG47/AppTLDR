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
