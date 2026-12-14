import axios from 'axios';

export function parseContentDispositionFilename(
  header: string | undefined,
  fallback: string
): string {
  if (!header) {
    return fallback;
  }

  const utf8Match = /filename\*=UTF-8''([^;\r\n]+)/i.exec(header);
  if (utf8Match && utf8Match[1]) {
    try {
      const decoded = decodeURIComponent(utf8Match[1].trim()).replace(/[/\\]/g, '');
      if (decoded) {
        return decoded;
      }
    } catch {
      // ignore malformed URI sequence and fall through
    }
  }

  const quotedMatch = /filename="([^"\r\n]+)"/i.exec(header);
  if (quotedMatch && quotedMatch[1]) {
    const cleaned = quotedMatch[1].trim().replace(/[/\\]/g, '');
    if (cleaned) {
      return cleaned;
    }
  }

  const plainMatch = /filename=([^;\r\n]+)/i.exec(header);
  if (plainMatch && plainMatch[1]) {
    const cleaned = plainMatch[1].trim().replace(/^["']|["']$/g, '').replace(/[/\\]/g, '');
    if (cleaned) {
      return cleaned;
    }
  }

  return fallback;
}

export function triggerBrowserDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  try {
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = filename;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
  } finally {
    URL.revokeObjectURL(url);
  }
}

export async function extractDownloadErrorMessage(
  err: unknown,
  fallback = 'Failed to download invoice PDF'
): Promise<string> {
  if (axios.isAxiosError(err)) {
    const status = err.response?.status;
    const data = err.response?.data;

    if (data instanceof Blob && typeof data.text === 'function') {
      try {
        const text = await data.text();
        if (text) {
          const parsed = JSON.parse(text) as { message?: string };
          if (parsed?.message) {
            return parsed.message;
          }
        }
      } catch {
        // fallback to status-based message below
      }
    } else if (data && typeof data === 'object' && 'message' in data) {
      const msg = (data as { message?: string }).message;
      if (msg) {
        return msg;
      }
    }

    if (status === 403) {
      return 'You do not have permission to download this invoice PDF.';
    }
    if (status === 404) {
      return 'Invoice not found.';
    }
    if (!err.response) {
      return 'Network error while downloading the PDF. Please check your connection and try again.';
    }
    return err.message || fallback;
  }

  if (err instanceof Error && err.message) {
    return err.message;
  }
  return fallback;
}
