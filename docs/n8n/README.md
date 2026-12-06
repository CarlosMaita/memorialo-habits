# Memorialo Blog — n8n Senior Copywriter Workflows (EN / ES / PT)

Esta carpeta contiene **3 workflows independientes de n8n** para publicar artículos SEO en un solo idioma (sin necesidad de traducirlos ni reconstruir el servidor):

1. `memorialo-copy-en-us.json` — **Senior Copywriter EN (EE.UU.)** → publica en `https://memorialo.com/en/blog/<slug>/`
2. `memorialo-copy-es-latam-es.json` — **Senior Copywriter ES (LATAM y España)** → publica en `https://memorialo.com/es/blog/<slug>/`
3. `memorialo-copy-pt-br-pt.json` — **Senior Copywriter PT (Brasil y Portugal)** → publica en `https://memorialo.com/pt/blog/<slug>/`

## Cómo configurarlos en n8n (3 minutos)

1. En tu instancia de n8n, define estas 2 variables de entorno (o sustitúyelas directo en los nodos HTTP):
   * `OPENAI_API_KEY`: tu clave de OpenAI (o cambia la URL del nodo LLM a Gemini/Claude/OpenRouter si prefieres).
   * `MEMORIALO_BLOG_API_KEY`: la clave `BLOG_API_KEY` configurada en `/opt/memorialo-habits/.env.api` en tu VPS.
2. Importa los 3 archivos `.json` en n8n (**Workflows → Import from File**).
3. Haz clic en **Test Workflow** en uno de ellos y verifica la respuesta `201 Created` con el enlace directo del artículo ya publicado en vivo.
4. Activa el interruptor **Active** en cada workflow.

## Contrato del Endpoint de Publicación

* **POST** `https://memorialo.com/api/v1/blog/posts`
* **Header:** `x-blog-api-key: <BLOG_API_KEY>`
* **Body JSON:**
  ```json
  {
    "lang": "es",
    "slug": "metodo-repeticion-espaciada-habitos",
    "title": "Cómo la repetición espaciada fortalece tu memoria y tus hábitos",
    "description": "Aprende a combinar memoria activa y hábitos diarios en 21 días consecutivos sin saturarte.",
    "category": "memory",
    "targetKeyword": "repeticion espaciada habitos",
    "tags": ["memoria", "habitos", "aprendizaje"],
    "author": "Redacción Memorialo",
    "contentMarkdown": "## Por qué olvidamos lo que estudiamos\n\nTexto del artículo...",
    "faqs": [
      { "question": "¿Cuántos minutos al día necesito?", "answer": "Con 15 a 25 minutos diarios constantes basta." }
    ],
    "status": "PUBLISHED"
  }
  ```
* **Categorías válidas:** `habit-science`, `memory`, `methodologies`, `productivity`, `career-growth`, `guides`.
* **Anti-duplicados:** `GET https://memorialo.com/api/v1/blog/posts?lang=es&limit=50` devuelve todos los artículos ya publicados en ese idioma.
