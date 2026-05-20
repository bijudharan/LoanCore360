import React, { useEffect, useState } from 'react';

const DOCX_MIME =
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document';

// Inline document preview used inside the shared Modal. Knows how to render:
//   - images       → <img>
//   - PDFs         → <iframe> (browser's native viewer)
//   - DOCX         → HTML converted via mammoth.js (lazy-imported so it isn't
//                    in the initial bundle for users who never open a Word doc)
//   - anything else → a friendly "can't render inline" fallback with a
//                     Download button
//
// Props:
//   blobUrl, contentType, name
const DocPreview = ({ blobUrl, contentType, name }) => {
  const [docxHtml, setDocxHtml] = useState(null);
  const [docxError, setDocxError] = useState(false);

  useEffect(() => {
    setDocxHtml(null);
    setDocxError(false);
    if (contentType !== DOCX_MIME || !blobUrl) return;

    let cancelled = false;
    (async () => {
      try {
        // Lazy-load mammoth - it's ~250 KB minified, no point shipping it on
        // every page load.
        const mammoth = await import('mammoth/mammoth.browser');
        const resp = await fetch(blobUrl);
        const arrayBuffer = await resp.arrayBuffer();
        const result = await mammoth.convertToHtml({ arrayBuffer });
        if (!cancelled) setDocxHtml(result.value || '');
      } catch {
        if (!cancelled) setDocxError(true);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [blobUrl, contentType]);

  if (!blobUrl) return null;

  if (contentType?.startsWith('image/')) {
    return (
      <img
        src={blobUrl}
        alt={name}
        style={{
          maxWidth: '100%',
          maxHeight: '75vh',
          display: 'block',
          margin: '0 auto',
        }}
      />
    );
  }

  if (contentType === 'application/pdf') {
    return (
      <iframe
        src={blobUrl}
        title={name}
        style={{ width: '100%', height: '75vh', border: 'none' }}
      />
    );
  }

  if (contentType === DOCX_MIME) {
    if (docxError) {
      return (
        <div style={{ textAlign: 'center', padding: 24 }}>
          <p className="text-muted">
            Couldn't render this Word document inline. You can still download it.
          </p>
          <a href={blobUrl} download={name} className="btn btn-primary">
            Download to view
          </a>
        </div>
      );
    }
    if (docxHtml == null) {
      return (
        <div style={{ textAlign: 'center', padding: 24 }}>
          <p className="text-muted">Rendering Word document…</p>
        </div>
      );
    }
    return (
      <div
        style={{
          maxHeight: '75vh',
          overflow: 'auto',
          padding: '8px 16px',
          background: '#fff',
          color: '#111',
          lineHeight: 1.5,
          fontFamily: 'Calibri, Arial, sans-serif',
        }}
        // mammoth produces sanitized HTML (no scripts) from the .docx XML -
        // safe to drop directly into the modal.
        dangerouslySetInnerHTML={{ __html: docxHtml }}
      />
    );
  }

  // Last-resort fallback for things we can't render in a tab (xlsx, zip, etc.)
  return (
    <div style={{ textAlign: 'center', padding: 24 }}>
      <p className="text-muted">
        This file type ({contentType || 'unknown'}) can't be previewed inline.
      </p>
      <a href={blobUrl} download={name} className="btn btn-primary">
        Download to view
      </a>
    </div>
  );
};

export default DocPreview;
