import 'dotenv/config';
import express from 'express';
import fs from 'fs';
import path from 'path';
import crypto from 'crypto';
import { GoogleGenAI } from '@google/genai';

const PORT = 3000;
const ROOT_DIR = process.cwd();
const CLOUD_DOCS_DIR = path.resolve(ROOT_DIR, '.yt_cloud_docs');

if (!fs.existsSync(CLOUD_DOCS_DIR)) {
  fs.mkdirSync(CLOUD_DOCS_DIR, { recursive: true });
}

type AiDocumentAction =
  | 'generate_letter'
  | 'rewrite'
  | 'fix_grammar'
  | 'translate'
  | 'summarize'
  | 'extract_data'
  | 'detect_missing'
  | 'explain'
  | 'generate_report'
  | 'ocr_reconstruct';

const VALID_ACTIONS: ReadonlySet<string> = new Set([
  'generate_letter',
  'rewrite',
  'fix_grammar',
  'translate',
  'summarize',
  'extract_data',
  'detect_missing',
  'explain',
  'generate_report',
  'ocr_reconstruct',
]);

const ALLOWED_IMAGE_MIME: ReadonlySet<string> = new Set([
  'image/png',
  'image/jpeg',
  'image/webp',
]);

function safeCloudPath(fileId: string): string | null {
  const clean = fileId.trim();
  if (!/^[a-zA-Z0-9_-]{1,80}$/.test(clean)) return null;
  const resolved = path.resolve(CLOUD_DOCS_DIR, `${clean}.json`);
  if (!resolved.startsWith(CLOUD_DOCS_DIR + path.sep)) return null;
  return resolved;
}

function buildSystemInstruction(): string {
  return [
    'You are a careful Ethiopian official documentation, legal/administrative correspondence, and PDF structuring assistant for Yt/Survey/PDF Editor.',
    'Support Amharic (Ethiopic Unicode), English, and bilingual Amharic+English official administrative terminology accurately.',
    'STRICT NON-FABRICATION RULE: Never invent personal names, parcel UPINs, Kebele IDs, monetary amounts, registration numbers, dates, or legal claims not supplied by the user.',
    'Whenever user data is missing, use explicit bracketed placeholders such as [ስም / Full Name] or [ቀን / Date] and clearly list missing required information.',
    'Always conclude correspondence or legal/official outputs with a concise reminder for human review before official signature or issuance.',
  ].join(' ');
}

function buildActionPrompt(action: AiDocumentAction, payload: {
  prompt: string;
  content: string;
  targetLanguage: string;
  docType: string;
}): string {
  const { prompt, content, targetLanguage, docType } = payload;
  switch (action) {
    case 'generate_letter':
      return `Draft a complete, well-structured official Ethiopian ${docType || 'official letter'} in ${targetLanguage || 'Amharic and English'}.\nUser instructions & details:\n${prompt}\n\nExisting context:\n${content || '(none)'}`;
    case 'rewrite':
      return `Rewrite and refine the following document in a clear, formal institutional style (${targetLanguage || 'preserve original language'}):\n\n${content || prompt}`;
    case 'fix_grammar':
      return `Correct spelling, Amharic/English grammar, punctuation, and clarity while preserving exact facts and numbers:\n\n${content || prompt}`;
    case 'translate':
      return `Translate accurately into ${targetLanguage || 'Amharic'} while preserving institutional terminology, numbers, and document formatting:\n\n${content || prompt}`;
    case 'summarize':
      return `Summarize the key facts, obligations, dates, and monetary figures cleanly using bullet points:\n\n${content || prompt}`;
    case 'extract_data':
      return `Extract structured key-value data (names, IDs, dates, parcel numbers, monetary amounts, addresses, obligations) from this text into a clean organized list:\n\n${content || prompt}`;
    case 'detect_missing':
      return `Audit this document for missing required fields, unclear dates, missing signatures/stamps, or incomplete party details. List every gap clearly:\n\n${content || prompt}`;
    case 'explain':
      return `Explain the purpose, legal/administrative obligations, and practical steps of this document in plain ${targetLanguage || 'Amharic & English'}:\n\n${content || prompt}`;
    case 'generate_report':
      return `Generate a structured institutional report with Heading, Executive Summary, Findings/Data, Recommendations, and Signature Block based strictly on:\n\n${prompt}\n${content}`;
    case 'ocr_reconstruct':
      return `Extract all readable Amharic and English text, headings, key-value lines, tables, and form structure from the supplied scanned page image accurately. Preserve reading order and formatting. Use [UNCLEAR] for illegible text.`;
  }
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '12mb' }));

  app.get('/api/health', (_req, res) => {
    res.json({
      ok: true,
      aiConfigured: Boolean(process.env.GEMINI_API_KEY && process.env.GEMINI_API_KEY !== 'MY_GEMINI_API_KEY'),
      timestamp: Date.now(),
    });
  });

  app.post('/api/ai/document', async (req, res) => {
    try {
      const apiKey = process.env.GEMINI_API_KEY;
      if (!apiKey || apiKey === 'MY_GEMINI_API_KEY') {
        res.status(503).json({
          error:
            'GEMINI_API_KEY is not configured in server secrets. Configure it in AI Studio Secrets or .env to use the AI Document Assistant.',
        });
        return;
      }

      const body = (req.body || {}) as Record<string, unknown>;
      const action = typeof body.action === 'string' && VALID_ACTIONS.has(body.action)
        ? (body.action as AiDocumentAction)
        : null;
      if (!action) {
        res.status(400).json({ error: 'Invalid or unsupported AI document action.' });
        return;
      }

      const prompt = typeof body.prompt === 'string' ? body.prompt.slice(0, 12000) : '';
      const content = typeof body.content === 'string' ? body.content.slice(0, 40000) : '';
      const targetLanguage = typeof body.targetLanguage === 'string' ? body.targetLanguage.slice(0, 60) : 'Amharic & English';
      const docType = typeof body.docType === 'string' ? body.docType.slice(0, 120) : 'Official Document';
      const imageBase64 = typeof body.imageBase64 === 'string' ? body.imageBase64 : '';
      const imageMimeType = typeof body.imageMimeType === 'string' ? body.imageMimeType : '';

      const ai = new GoogleGenAI({
        apiKey,
        httpOptions: {
          headers: { 'User-Agent': 'aistudio-build' },
        },
      });

      const userText = buildActionPrompt(action, {
        prompt,
        content,
        targetLanguage,
        docType,
      });

      const contents: unknown[] = [{ text: userText }];
      if (action === 'ocr_reconstruct' || imageBase64) {
        if (!ALLOWED_IMAGE_MIME.has(imageMimeType) || imageBase64.length > 10_000_000) {
          res.status(400).json({ error: 'Invalid or oversized image for OCR reconstruction.' });
          return;
        }
        contents.push({
          inlineData: {
            mimeType: imageMimeType,
            data: imageBase64,
          },
        });
      }

      const response = await ai.models.generateContent({
        model: 'gemini-4-hydrogen',
        contents: contents as never,
        config: {
          systemInstruction: buildSystemInstruction(),
          temperature: action === 'ocr_reconstruct' || action === 'extract_data' ? 0.1 : 0.35,
        },
      });

      const outputText = response.text || '';
      if (!outputText.trim()) {
        res.status(502).json({ error: 'Empty response received from Gemini AI.' });
        return;
      }

      res.json({
        ok: true,
        action,
        model: 'gemini-4-hydrogen',
        text: outputText,
        requiresHumanReview: true,
      });
    } catch (err) {
      const message = err instanceof Error ? err.message : 'AI request failed.';
      console.error('[AI Document API Error]', message);
      res.status(500).json({ error: message });
    }
  });

  // Cloud / Server Document Sync (scoped strictly to .yt_cloud_docs)
  app.get('/api/documents/sync', (_req, res) => {
    try {
      const files = fs.readdirSync(CLOUD_DOCS_DIR).filter((f) => f.endsWith('.json'));
      const items = files
        .map((f) => {
          try {
            const raw = fs.readFileSync(path.join(CLOUD_DOCS_DIR, f), 'utf8');
            return JSON.parse(raw) as Record<string, unknown>;
          } catch {
            return null;
          }
        })
        .filter((x): x is Record<string, unknown> => Boolean(x));
      res.json({ ok: true, documents: items });
    } catch (err) {
      res.status(500).json({ error: err instanceof Error ? err.message : 'Failed to list cloud docs.' });
    }
  });

  app.post('/api/documents/sync', (req, res) => {
    try {
      const body = (req.body || {}) as Record<string, unknown>;
      const rawId = typeof body.id === 'string' && body.id.trim()
        ? body.id.trim()
        : `cloud_${Date.now()}_${crypto.randomBytes(3).toString('hex')}`;
      const targetPath = safeCloudPath(rawId);
      if (!targetPath) {
        res.status(400).json({ error: 'Invalid cloud document ID.' });
        return;
      }

      const record = {
        id: rawId,
        title: typeof body.title === 'string' ? body.title.slice(0, 200) : 'Untitled Document',
        category: typeof body.category === 'string' ? body.category.slice(0, 80) : 'ውል/ቅፅ',
        kind: typeof body.kind === 'string' ? body.kind.slice(0, 40) : 'pdf',
        payload: body.payload ?? null,
        syncedAt: Date.now(),
      };
      fs.writeFileSync(targetPath, JSON.stringify(record, null, 2), 'utf8');
      res.json({ ok: true, document: record });
    } catch (err) {
      res.status(500).json({ error: err instanceof Error ? err.message : 'Failed to save cloud doc.' });
    }
  });

  app.delete('/api/documents/sync/:id', (req, res) => {
    try {
      const targetPath = safeCloudPath(req.params.id || '');
      if (!targetPath) {
        res.status(400).json({ error: 'Invalid document ID.' });
        return;
      }
      if (fs.existsSync(targetPath)) {
        fs.unlinkSync(targetPath);
      }
      res.json({ ok: true });
    } catch (err) {
      res.status(500).json({ error: err instanceof Error ? err.message : 'Delete failed.' });
    }
  });

  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: {
        middlewareMode: true,
        hmr: process.env.DISABLE_HMR === 'true' ? false : undefined,
      },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(ROOT_DIR, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`YT Studio server running on http://0.0.0.0:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start YT Studio server:', err);
  process.exit(1);
});
