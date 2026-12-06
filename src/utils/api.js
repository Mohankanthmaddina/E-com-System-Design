/**
 * Normalizes API list responses that may be either a plain array
 * or a paginated/wrapped object (e.g. Spring Data Page `{ content: [...] }`).
 */
export const extractList = (data) => {
    if (Array.isArray(data)) return data;
    if (Array.isArray(data?.content)) return data.content;
    if (Array.isArray(data?.products)) return data.products;
    return [];
};
