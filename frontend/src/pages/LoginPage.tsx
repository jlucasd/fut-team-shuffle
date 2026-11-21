import { useState, useEffect, FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuthStore } from '../stores/authStore';
import api from '../lib/api';
import { loadHomePage } from './lazyPages';
import { apiErrorMessage, requestPasswordReset } from '../services/authService';

export function LoginPage() {
  // Fetch the next screen while the user types
  useEffect(() => {
    loadHomePage();
  }, []);

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [resetState, setResetState] = useState<'idle' | 'sending' | 'sent'>('idle');
  const [resetMessage, setResetMessage] = useState('');
  const login = useAuthStore((state) => state.login);
  const navigate = useNavigate();

  /** "Esqueci minha senha": the server e-mails a one-time link to the owner. */
  async function handleForgotPassword() {
    setResetState('sending');
    setResetMessage('');
    try {
      const { email } = await requestPasswordReset();
      setResetState('sent');
      setResetMessage(`Enviamos um link para ${email}. Ele vale por 30 minutos. Confira também o spam.`);
    } catch (err) {
      setResetState('idle');
      setResetMessage(apiErrorMessage(err, 'Não foi possível enviar o e-mail. Tente novamente.'));
    }
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError('');
    setLoading(true);

    try {
      const response = await api.post('/api/auth/login', { username, password });
      login(response.data.token);
      navigate('/');
    } catch (err: unknown) {
      if (err && typeof err === 'object' && 'response' in err) {
        const axiosError = err as { response?: { status: number } };
        if (axiosError.response?.status === 401) {
          setError('Credenciais inválidas');
        } else {
          setError('Erro ao fazer login. Tente novamente.');
        }
      } else {
        setError('Erro de conexão. Verifique sua internet.');
      }
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="flex items-center justify-center min-h-[80vh]">
      <div className="w-full max-w-sm bg-gavioes-dark-gray rounded-lg p-8 border border-gavioes-yellow/20">
        <h1 className="text-3xl font-title text-gavioes-yellow text-center mb-6">
          Login
        </h1>

        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <div>
            <label htmlFor="username" className="block text-sm font-body text-gavioes-white/80 mb-1">
              Usuário
            </label>
            <input
              id="username"
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              className="w-full px-3 py-2 bg-gavioes-black border border-gavioes-yellow/30 rounded text-gavioes-white font-body focus:outline-none focus:border-gavioes-yellow"
              required
            />
          </div>

          <div>
            <label htmlFor="password" className="block text-sm font-body text-gavioes-white/80 mb-1">
              Senha
            </label>
            <input
              id="password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full px-3 py-2 bg-gavioes-black border border-gavioes-yellow/30 rounded text-gavioes-white font-body focus:outline-none focus:border-gavioes-yellow"
              required
            />
          </div>

          {error && (
            <p className="text-red-400 text-sm font-body" role="alert">{error}</p>
          )}

          <button
            type="submit"
            disabled={loading}
            className="w-full py-2 bg-gavioes-yellow text-gavioes-black font-title text-lg rounded hover:bg-gavioes-yellow/90 transition-colors disabled:opacity-50"
          >
            {loading ? 'Entrando...' : 'Entrar'}
          </button>

          <div className="text-center">
            {resetState === 'sent' ? (
              <p className="text-sm text-gavioes-yellow font-body" role="status">{resetMessage}</p>
            ) : (
              <>
                <button
                  type="button"
                  onClick={handleForgotPassword}
                  disabled={resetState === 'sending'}
                  className="text-sm text-gavioes-white/60 hover:text-gavioes-yellow font-body underline-offset-2 hover:underline disabled:opacity-50"
                >
                  {resetState === 'sending' ? 'Enviando e-mail...' : 'Esqueci minha senha'}
                </button>
                {resetMessage && (
                  <p className="text-red-400 text-sm font-body mt-2" role="alert">{resetMessage}</p>
                )}
              </>
            )}
          </div>
        </form>
      </div>
    </div>
  );
}
