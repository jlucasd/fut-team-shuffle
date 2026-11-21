import api from '../lib/api';

/** "Esqueci minha senha": the server e-mails a one-time link to the configured address. */
export async function requestPasswordReset(): Promise<{ email: string }> {
  const response = await api.post<{ email: string }>('/api/auth/esqueci-senha');
  return response.data;
}

export async function resetPassword(token: string, novaSenha: string): Promise<void> {
  await api.post('/api/auth/redefinir-senha', { token, novaSenha });
}

/** Message from the API error body, or a fallback. */
export function apiErrorMessage(error: unknown, fallback: string): string {
  const data = (error as { response?: { data?: { mensagem?: string; errors?: { mensagem: string }[] } } })
    ?.response?.data;
  return data?.mensagem ?? data?.errors?.[0]?.mensagem ?? fallback;
}
