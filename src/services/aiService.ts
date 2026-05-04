import { NativeModules } from 'react-native';

const { ScreenTranslator } = NativeModules;

export interface TextBlock {
  text: string;
  boundingBox: {
    left: number;
    top: number;
    right: number;
    bottom: number;
  };
}

export interface MergedGroup {
  text: string;
  translated: string;
  boundingBox: {
    left: number;
    top: number;
    right: number;
    bottom: number;
  };
}

export interface AiSettings {
  apiKey: string;
  baseUrl: string;
  model: string;
  targetLang: string;
}

interface AiResponse {
  groups: {
    text: string;
    translated: string;
    left: number;
    top: number;
    right: number;
    bottom: number;
  }[];
}

export async function analyzeScreen(
  imageBase64: string,
  textBlocks: TextBlock[],
  settings: AiSettings
): Promise<MergedGroup[]> {
  const ocrContext = textBlocks
    .map(
      (b, i) =>
        `[${i}] "${b.text}" at (${b.boundingBox.left},${b.boundingBox.top},${b.boundingBox.right},${b.boundingBox.bottom})`
    )
    .join('\n');

  const prompt = `You are given a screenshot of a mobile app and OCR-detected text blocks with their bounding boxes.

Your tasks:
1. Group text blocks that belong to the same logical unit (same label, same sentence, same UI element, same paragraph) into single merged boxes.
2. Translate the merged text to ${settings.targetLang}.

Rules:
- Combine text into one string, preserving reading order
- Set bounding box to the union of all member boxes (smallest rect that contains all)
- Each group should be a coherent, self-contained piece of text
- Keep groups separate if they are clearly distinct UI elements or different pieces of content
- Preserve the original text exactly as OCR detected it in the "text" field
- Provide a natural, accurate translation in the "translated" field
- If the text is already in ${settings.targetLang}, the translation should be the same as the original
- If a text block is a brand name, product name, or proper noun that shouldn't be translated, keep it as-is

OCR text blocks detected:
${ocrContext}

Return a JSON object with a "groups" array. Each group has "text" (original), "translated", and bounding box coordinates.`;

  const baseUrl = settings.baseUrl.replace(/\/+$/, '');

  const body = {
    model: settings.model,
    messages: [
      {
        role: 'user',
        content: [
          {
            type: 'image_url',
            image_url: {
              url: `data:image/jpeg;base64,${imageBase64}`,
            },
          },
          {
            type: 'text',
            text: prompt,
          },
        ],
      },
    ],
    response_format: {
      type: 'json_schema',
      json_schema: {
        name: 'translated_groups',
        strict: true,
        schema: {
          type: 'object',
          properties: {
            groups: {
              type: 'array',
              items: {
                type: 'object',
                properties: {
                  text: { type: 'string' },
                  translated: { type: 'string' },
                  left: { type: 'number' },
                  top: { type: 'number' },
                  right: { type: 'number' },
                  bottom: { type: 'number' },
                },
                required: ['text', 'translated', 'left', 'top', 'right', 'bottom'],
                additionalProperties: false,
              },
            },
          },
          required: ['groups'],
          additionalProperties: false,
        },
      },
    },
  };

  const response = await fetch(`${baseUrl}/chat/completions`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${settings.apiKey}`,
    },
    body: JSON.stringify(body),
  });

  if (!response.ok) {
    const errText = await response.text();
    throw new Error(`API error ${response.status}: ${errText}`);
  }

  const json = await response.json();
  const content = json.choices?.[0]?.message?.content;

  if (!content) {
    throw new Error('No content in API response');
  }

  const parsed: AiResponse = JSON.parse(content);

  return parsed.groups.map((g) => ({
    text: g.text,
    translated: g.translated,
    boundingBox: {
      left: Math.round(g.left),
      top: Math.round(g.top),
      right: Math.round(g.right),
      bottom: Math.round(g.bottom),
    },
  }));
}

export async function captureAndAnalyze(
  settings: AiSettings
): Promise<MergedGroup[]> {
  const frameData = await ScreenTranslator.captureFrameForAI();

  if (!frameData?.imageBase64) {
    throw new Error('No captured frame available');
  }

  const textBlocks: TextBlock[] = frameData.textBlocks || [];

  if (textBlocks.length === 0) {
    return [];
  }

  const mergedGroups = await analyzeScreen(
    frameData.imageBase64,
    textBlocks,
    settings
  );

  const overlayJson = JSON.stringify(
    mergedGroups.map((g) => ({
      text: g.translated,
      boundingBox: g.boundingBox,
    }))
  );

  await ScreenTranslator.updateOverlayFromAI(overlayJson);

  return mergedGroups;
}
