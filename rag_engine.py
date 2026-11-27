"""
Lightweight Zero-Cost Vector Store & RAG Engine.
Uses official Google Developer API gemini-embedding-001 (free tier) + Cosine Similarity.
Requires zero external vector databases (no chromadb, no docker containers).
Stores persistent embeddings directly in local JSON vector indexes.
Supports multi-format document ingestion (.pdf, .md, .txt) and source citations.
"""
import os
import json
import math
import io
import urllib.request
import urllib.error
from typing import List, Dict, Any, Optional
from dotenv import load_dotenv

load_dotenv()

from llm_client import call_llm

EMBEDDING_MODEL = "gemini-embedding-001"
VECTOR_STORAGE_FILE = os.path.join(os.path.dirname(__file__), "rag_vector_store.json")
DOCUMENTS_DIR = os.path.join(os.path.dirname(__file__), "documents")

def cosine_similarity(v1: List[float], v2: List[float]) -> float:
    dot = sum(a * b for a, b in zip(v1, v2))
    norm1 = math.sqrt(sum(a * a for a, b in zip(v1, v2)))
    norm2 = math.sqrt(sum(b * b for a, b in zip(v1, v2)))
    if norm1 == 0 or norm2 == 0:
        return 0.0
    return dot / (norm1 * norm2)

class DocumentRAGEngine:
    def __init__(self):
        self.api_key = os.getenv("GEMINI_API_KEY")
        self.documents_index: List[Dict[str, Any]] = []
        os.makedirs(DOCUMENTS_DIR, exist_ok=True)
        self.load_index()

    def get_embedding(self, text: str) -> List[float]:
        """Calls Google's free-tier embedding model with retry and fallback."""
        if not self.api_key:
            # Fallback pseudo-embedding based on character n-grams if API key is absent
            return self._fallback_embedding(text)

        url = f"https://generativelanguage.googleapis.com/v1beta/models/{EMBEDDING_MODEL}:embedContent?key={self.api_key}"
        payload = {"content": {"parts": [{"text": text[:2000]}]}}
        data_bytes = json.dumps(payload).encode("utf-8")
        req = urllib.request.Request(url, data=data_bytes, headers={"Content-Type": "application/json"})

        try:
            with urllib.request.urlopen(req, timeout=15) as resp:
                data = json.loads(resp.read().decode("utf-8"))
                return data["embedding"]["values"]
        except Exception as e:
            print(f"[Warning] Gemini embedding call failed: {e}. Using fallback vectorizer.")
            return self._fallback_embedding(text)

    def _fallback_embedding(self, text: str, dim: int = 128) -> List[float]:
        """Deterministic hash-based frequency vector for offline or rate-limited environments."""
        vec = [0.0] * dim
        words = text.lower().split()
        for w in words:
            idx = abs(hash(w)) % dim
            vec[idx] += 1.0
        norm = math.sqrt(sum(x * x for x in vec))
        if norm > 0:
            vec = [x / norm for x in vec]
        return vec

    def chunk_text(self, text: str, chunk_size: int = 450, overlap: int = 50) -> List[str]:
        """Splits long markdown/prose/policy documents into coherent paragraph chunks."""
        paragraphs = [p.strip() for p in text.split("\n\n") if p.strip()]
        chunks = []
        current_chunk = []
        current_len = 0

        for p in paragraphs:
            p_len = len(p)
            if current_len + p_len > chunk_size and current_chunk:
                chunks.append("\n\n".join(current_chunk))
                current_chunk = [p]
                current_len = p_len
            else:
                current_chunk.append(p)
                current_len += p_len

        if current_chunk:
            chunks.append("\n\n".join(current_chunk))

        # If document had no double newlines, chunk by sentences or length
        if not chunks and text.strip():
            lines = [l.strip() for l in text.splitlines() if l.strip()]
            cur = ""
            for l in lines:
                if len(cur) + len(l) > chunk_size and cur:
                    chunks.append(cur)
                    cur = l
                else:
                    cur = (cur + " " + l).strip()
            if cur:
                chunks.append(cur)

        return chunks if chunks else [text.strip()]

    def extract_text_from_bytes(self, filename: str, content_bytes: bytes) -> str:
        """Extracts plain text from PDF, Markdown, Text, or JSON files."""
        lower = filename.lower()
        if lower.endswith(".pdf"):
            try:
                import pypdf
                reader = pypdf.PdfReader(io.BytesIO(content_bytes))
                pages_text = []
                for i, page in enumerate(reader.pages):
                    t = page.extract_text()
                    if t and t.strip():
                        pages_text.append(f"--- Page {i+1} ---\n" + t.strip())
                extracted = "\n\n".join(pages_text)
                if not extracted.strip():
                    raise ValueError("No readable text found in PDF.")
                return extracted
            except Exception as e:
                raise ValueError(f"Failed to parse PDF '{filename}': {e}")
        else:
            # Plain text, Markdown, JSON, CSV
            try:
                return content_bytes.decode("utf-8")
            except UnicodeDecodeError:
                return content_bytes.decode("latin-1")

    def ingest_document(self, doc_name: str, text_content: str) -> Dict[str, Any]:
        """
        Processes and indexes a document with semantic embeddings.
        Replaces existing chunks if doc_name already exists to avoid duplicates.
        """
        if not text_content or not text_content.strip():
            raise ValueError(f"Document content for '{doc_name}' is empty.")

        # Remove previous chunks of this document if updating
        self.documents_index = [d for d in self.documents_index if d.get("doc_name") != doc_name]

        chunks = self.chunk_text(text_content)
        new_entries = []
        for i, chunk in enumerate(chunks):
            vec = self.get_embedding(chunk)
            entry = {
                "doc_name": doc_name,
                "chunk_id": i + 1,
                "text": chunk,
                "embedding": vec
            }
            new_entries.append(entry)

        self.documents_index.extend(new_entries)
        self.save_index()

        # Also persist raw file to documents/ if not already saved
        file_path = os.path.join(DOCUMENTS_DIR, doc_name)
        try:
            with open(file_path, "w", encoding="utf-8") as f:
                f.write(text_content)
        except Exception:
            pass

        return {
            "doc_name": doc_name,
            "chunks_added": len(new_entries),
            "total_documents": len(set(d["doc_name"] for d in self.documents_index)),
            "total_chunks": len(self.documents_index)
        }

    def get_indexed_documents(self) -> List[Dict[str, Any]]:
        """Returns list of currently indexed documents with summary statistics."""
        docs_map: Dict[str, Dict[str, Any]] = {}
        for item in self.documents_index:
            name = item.get("doc_name", "Unknown Document")
            if name not in docs_map:
                docs_map[name] = {
                    "doc_name": name,
                    "chunks_count": 0,
                    "sample_preview": item.get("text", "")[:160].strip() + "...",
                    "char_count": 0
                }
            docs_map[name]["chunks_count"] += 1
            docs_map[name]["char_count"] += len(item.get("text", ""))

        return list(docs_map.values())

    def delete_document(self, doc_name: str) -> bool:
        """Removes a document and its embedding vectors from the index."""
        initial_len = len(self.documents_index)
        self.documents_index = [d for d in self.documents_index if d.get("doc_name") != doc_name]
        deleted = len(self.documents_index) < initial_len
        if deleted:
            self.save_index()
            # Also remove physical file if present
            file_path = os.path.join(DOCUMENTS_DIR, doc_name)
            if os.path.exists(file_path):
                try:
                    os.remove(file_path)
                except Exception:
                    pass
        return deleted

    def search_similar(self, query: str, top_k: int = 3, doc_filter: Optional[str] = None) -> List[Dict[str, Any]]:
        """Finds the most semantically relevant text passages using cosine similarity."""
        if not self.documents_index:
            return []

        candidates = self.documents_index
        if doc_filter and doc_filter.strip() and doc_filter != "all":
            candidates = [d for d in candidates if d.get("doc_name") == doc_filter]
            if not candidates:
                candidates = self.documents_index  # Fallback to all if filter unmatched

        q_vec = self.get_embedding(query)
        scored = []
        for item in candidates:
            score = cosine_similarity(q_vec, item["embedding"])
            scored.append({
                "doc_name": item["doc_name"],
                "chunk_id": item["chunk_id"],
                "text": item["text"],
                "similarity": round(float(score), 4)
            })

        scored.sort(key=lambda x: x["similarity"], reverse=True)
        return scored[:top_k]

    def answer_question(self, question: str, doc_filter: Optional[str] = None) -> Dict[str, Any]:
        """Retrieval Augmented Generation with verified source references and grounded answers."""
        if not self.documents_index:
            return {
                "success": False,
                "question": question,
                "answer": "No documents are currently indexed in the system. Please upload a policy or terms document first.",
                "sources": []
            }

        retrieved = self.search_similar(question, top_k=3, doc_filter=doc_filter)
        if not retrieved or retrieved[0]["similarity"] < 0.20:
            return {
                "success": True,
                "question": question,
                "answer": "I could not find relevant clauses or information regarding this in the uploaded documents.",
                "sources": []
            }

        context = "\n---\n".join([f"Source [{r['doc_name']} (Chunk {r['chunk_id']})]:\n{r['text']}" for r in retrieved])

        prompt = f"""You are a professional enterprise policy, legal, and document analyst.
Answer the user's question accurately, clearly, and concisely, strictly grounded in the retrieved documentation passages below.
Mention the specific document name and key policy terms or timeframes where relevant.
If the answer cannot be determined directly from the context, state that clearly without guessing or fabricating facts.

Retrieved Documentation Context:
{context}

Question:
{question}

Grounded Answer:"""

        try:
            answer = call_llm(prompt, max_tokens=256)
        except Exception as e:
            answer = f"Error generating grounded answer: {e}"

        return {
            "success": True,
            "question": question,
            "answer": answer,
            "doc_filter": doc_filter,
            "sources": [
                {
                    "doc_name": r["doc_name"],
                    "chunk_id": r["chunk_id"],
                    "similarity": r["similarity"],
                    "snippet": (r["text"][:220] + "...") if len(r["text"]) > 220 else r["text"]
                }
                for r in retrieved
            ]
        }

    def save_index(self):
        with open(VECTOR_STORAGE_FILE, "w", encoding="utf-8") as f:
            json.dump(self.documents_index, f)

    def load_index(self):
        if os.path.exists(VECTOR_STORAGE_FILE):
            try:
                with open(VECTOR_STORAGE_FILE, "r", encoding="utf-8") as f:
                    self.documents_index = json.load(f)
            except Exception:
                self.documents_index = []

        # Fallback: auto-index documents directory if index is empty
        if not self.documents_index:
            if os.path.exists(DOCUMENTS_DIR):
                for fname in os.listdir(DOCUMENTS_DIR):
                    if fname.endswith(".md") or fname.endswith(".txt") or fname.endswith(".pdf"):
                        fpath = os.path.join(DOCUMENTS_DIR, fname)
                        try:
                            with open(fpath, "rb") as f:
                                b = f.read()
                            text = self.extract_text_from_bytes(fname, b)
                            self.ingest_document(fname, text)
                        except Exception as e:
                            print(f"[Warning] Auto-indexing {fname} failed: {e}")

_rag_engine = None

def get_rag_engine() -> DocumentRAGEngine:
    global _rag_engine
    if _rag_engine is None:
        _rag_engine = DocumentRAGEngine()
    return _rag_engine
