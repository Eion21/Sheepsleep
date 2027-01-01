import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import puppeteer from 'puppeteer-core';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..');
const OUT_DIR = path.join(__dirname, 'out');
const PREVIEW_DIR = path.join(OUT_DIR, 'preview');
const SOUNDTRACK = path.join(OUT_DIR, 'soundtrack.wav');

const FPS = 30;
const DURATION = 26.0;
const TOTAL_FRAMES = Math.round(FPS * DURATION); // 780

const VARIANTS = [
  {
    name: '16x9-es-sub-en',
    file: 'sheepsleep-1.4-promo-16x9-es-sub-en.mp4',
    width: 1920,
    height: 1080,
    query: 'aspect=16x9&lang=es&sub=en&render=1',
  },
  {
    name: '9x16-es-sub-en',
    file: 'sheepsleep-1.4-promo-9x16-es-sub-en.mp4',
    width: 1080,
    height: 1920,
    query: 'aspect=9x16&lang=es&sub=en&render=1',
  },
  {
    name: '16x9-en',
    file: 'sheepsleep-1.4-promo-16x9-en.mp4',
    width: 1920,
    height: 1080,
    query: 'aspect=16x9&lang=en&sub=none&render=1',
  },
];

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.mjs': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.ttf': 'font/ttf',
  '.wav': 'audio/wav',
};

function resolveRoute(urlPath) {
  const clean = urlPath.split('?')[0];
  if (clean === '/favicon.ico') {
    return '__FAVICON__';
  }
  if (clean === '/' || clean === '/studio.html') {
    return path.join(__dirname, 'studio.html');
  }
  if (clean.startsWith('/three/')) {
    return path.join(__dirname, 'node_modules', 'three', 'build', clean.slice('/three/'.length));
  }
  if (clean.startsWith('/fonts/')) {
    return path.join(REPO_ROOT, 'app', 'src', 'main', 'res', 'font', clean.slice('/fonts/'.length));
  }
  if (clean.startsWith('/logo/')) {
    return path.join(REPO_ROOT, 'Logo', clean.slice('/logo/'.length));
  }
  if (clean.startsWith('/screens/')) {
    return path.join(REPO_ROOT, 'fastlane', 'metadata', 'android', 'es-ES', 'images', 'phoneScreenshots', clean.slice('/screens/'.length));
  }
  return null;
}

function startServer() {
  return new Promise((resolve) => {
    const server = http.createServer((req, res) => {
      const target = resolveRoute(req.url || '/');
      if (target === '__FAVICON__') {
        res.writeHead(204);
        res.end();
        return;
      }
      if (!target || !fs.existsSync(target) || fs.statSync(target).isDirectory()) {
        res.writeHead(404);
        res.end('Not found');
        return;
      }
      const ext = path.extname(target).toLowerCase();
      res.writeHead(200, { 'Content-Type': MIME[ext] || 'application/octet-stream' });
      fs.createReadStream(target).pipe(res);
    });
    server.listen(0, '127.0.0.1', () => {
      const addr = server.address();
      resolve({ server, port: addr.port });
    });
  });
}

async function launchBrowser() {
  return puppeteer.launch({
    executablePath: '/usr/bin/google-chrome',
    headless: 'new',
    args: [
      '--no-sandbox',
      '--disable-setuid-sandbox',
      '--disable-dev-shm-usage',
      '--use-gl=angle',
      '--use-angle=swiftshader',
      '--enable-webgl',
      '--enable-unsafe-swiftshader',
      '--ignore-gpu-blocklist',
      '--disable-gpu-sandbox',
    ],
  });
}

async function openVariantPage(browser, port, variant) {
  const page = await browser.newPage();
  page.on('console', (msg) => {
    if (msg.type() === 'error') console.error(`[${variant.name}] console.error:`, msg.text());
  });
  page.on('pageerror', (err) => console.error(`[${variant.name}] pageerror:`, err.message));
  await page.setViewport({ width: variant.width, height: variant.height, deviceScaleFactor: 1 });
  const url = `http://127.0.0.1:${port}/studio.html?${variant.query}`;
  await page.goto(url, { waitUntil: 'networkidle0', timeout: 30000 });
  await page.evaluate(() => window.__READY__);
  return page;
}

async function runPreview(browser, port) {
  fs.mkdirSync(PREVIEW_DIR, { recursive: true });
  const jobs = [
    { variant: VARIANTS[0], times: [2.0, 6.5, 11.2, 16.0, 20.2, 24.4] },
    { variant: VARIANTS[1], times: [2.0, 11.2, 24.4] },
  ];
  for (const job of jobs) {
    const page = await openVariantPage(browser, port, job.variant);
    const t0 = Date.now();
    for (const t of job.times) {
      await page.evaluate((sec) => window.renderAtTime(sec), t);
      const outPath = path.join(PREVIEW_DIR, `${job.variant.name}-t${t.toFixed(1)}.png`);
      await page.screenshot({ path: outPath, type: 'png' });
      console.log(`preview saved: ${path.basename(outPath)}`);
    }
    const elapsed = ((Date.now() - t0) / job.times.length).toFixed(0);
    console.log(`[${job.variant.name}] avg PNG time: ${elapsed} ms/frame`);
    // Benchmark JPEG 95
    const tj = Date.now();
    for (let k = 0; k < 3; k++) {
      await page.evaluate((sec) => window.renderAtTime(sec), 6.0 + k * 0.2);
      await page.screenshot({ type: 'jpeg', quality: 95 });
    }
    console.log(`[${job.variant.name}] avg JPEG95 time: ${((Date.now() - tj) / 3).toFixed(0)} ms/frame`);
    await page.close();
  }
}

async function renderVariant(browser, port, variant) {
  fs.mkdirSync(OUT_DIR, { recursive: true });
  if (!fs.existsSync(SOUNDTRACK)) {
    throw new Error(`Missing soundtrack: ${SOUNDTRACK}`);
  }
  const outMp4 = path.join(OUT_DIR, variant.file);
  const page = await openVariantPage(browser, port, variant);

  console.log(`\n=== Rendering ${variant.name} (${variant.width}x${variant.height}, ${TOTAL_FRAMES} frames) ===`);
  const ffmpeg = spawn('ffmpeg', [
    '-y',
    '-f', 'image2pipe',
    '-vcodec', 'mjpeg',
    '-r', String(FPS),
    '-i', '-',
    '-i', SOUNDTRACK,
    '-map', '0:v',
    '-map', '1:a',
    '-c:v', 'libx264',
    '-pix_fmt', 'yuv420p',
    '-crf', '18',
    '-preset', 'medium',
    '-c:a', 'aac',
    '-b:a', '192k',
    '-movflags', '+faststart',
    '-shortest',
    outMp4,
  ], { stdio: ['pipe', 'ignore', 'inherit'] });

  const start = Date.now();
  for (let i = 0; i < TOTAL_FRAMES; i++) {
    const t = i / FPS;
    await page.evaluate((sec) => window.renderAtTime(sec), t);
    const buf = await page.screenshot({ type: 'jpeg', quality: 95 });
    const ok = ffmpeg.stdin.write(buf);
    if (!ok) {
      await new Promise((res) => ffmpeg.stdin.once('drain', res));
    }
    if ((i + 1) % 120 === 0 || i === TOTAL_FRAMES - 1) {
      const s = ((Date.now() - start) / 1000).toFixed(1);
      console.log(`  [${variant.name}] frame ${i + 1}/${TOTAL_FRAMES} (${s}s)`);
    }
  }
  ffmpeg.stdin.end();
  const code = await new Promise((res) => ffmpeg.on('close', res));
  await page.close();
  if (code !== 0) throw new Error(`ffmpeg exited with code ${code} for ${variant.name}`);
  const sizeMb = (fs.statSync(outMp4).size / 1024 / 1024).toFixed(2);
  console.log(`DONE: ${outMp4} (${sizeMb} MB)`);
}

async function main() {
  const args = process.argv.slice(2);
  const preview = args.includes('--preview');
  const all = args.includes('--all');
  const variantIdx = args.indexOf('--variant');
  const singleName = variantIdx >= 0 ? args[variantIdx + 1] : null;

  const { server, port } = await startServer();
  let browser;
  try {
    browser = await launchBrowser();
    if (preview) {
      await runPreview(browser, port);
    } else if (singleName) {
      const v = VARIANTS.find((x) => x.name === singleName);
      if (!v) throw new Error(`Unknown variant: ${singleName}`);
      await renderVariant(browser, port, v);
    } else if (all) {
      for (const v of VARIANTS) {
        await renderVariant(browser, port, v);
      }
    } else {
      console.log('Usage: node promo/render.mjs [--preview | --all | --variant <name>]');
    }
  } finally {
    if (browser) await browser.close();
    server.close();
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
