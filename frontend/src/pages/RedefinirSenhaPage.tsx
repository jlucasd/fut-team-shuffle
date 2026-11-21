import { FormEvent, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { apiErrorMessage, resetPassword } from '../services/authService';

const inputClass =
  'w-full px-3 py-2 bg-gavioes-black border border-gavioes-yellow/30 rounded text-gavioes-white font-body focus:outline-none focus:border-gavioes-yellow';

/** Opened from the e-mail link: lets the single admin user choose a new password. */
export function RedefinirSenhaPage() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';

  const [senha, setSenha] = useState('');
  const [confirmacao, setConfirmacao] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [done, setDone] = useState(false);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError('');
    if (senha.length < 8) {
      setError('A senha deve ter pelo menos 8 caracteres.');
      return;
    }
    if (senha !== confirmacao) {
      setError('As senhas não conferem.');
      return;
    }
    setLoading(true);
    try {
      await resetPassword(token, senha);
      setDone(true);
    } catch (err) {
      setError(apiErrorMessage(err, 'Não foi possível redefinir a senha. Tente novamente.'));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="flex items-center justify-center min-h-[80vh] px-4">
      <div className="w-full max-w-sm bg-gavioes-dark-gray rounded-lg p-8 border border-gavioes-yellow/20">
        <h1 className="text-3xl font-title text-gavioes-yellow text-center mb-6">Nova senha</h1>

        {!token && (
          <p className="text-red-400 text-sm font-body text-center" role="alert">
            Link incompleto. Abra o link exatamente como veio no e-mail ou{' '}
            <Link to="/login" className="underline">peça um novo</Link>.
          </p>
        )}

        {token && done && (
          <div className="text-center space-y-4">
            <p className="text-gavioes-white font-body">Senha alterada com sucesso! ✅</p>
            <p className="text-sm text-gavioes-white/60 font-body">
              Se você usa o app na Tela de Início do iPhone, entre por ele com a senha nova.
            </p>
            <Link
              to="/login"
              className="inline-block w-full py-2 bg-gavioes-yellow text-gavioes-black font-title text-lg rounded hover:bg-gavioes-yellow/90 transition-colors"
            >
              Ir para o login
            </Link>
          </div>
        )}

        {token && !done && (
          <form onSubmit={handleSubmit} className="flex flex-col gap-4">
            <div>
              <label htmlFor="senha" className="block text-sm font-body text-gavioes-white/80 mb-1">
                Nova senha
              </label>
              <input
                id="senha"
                type="password"
                autoComplete="new-password"
                value={senha}
                onChange={(e) => setSenha(e.target.value)}
                className={inputClass}
                minLength={8}
                required
              />
              <p className="text-xs text-gavioes-white/40 mt-1">Mínimo de 8 caracteres.</p>
            </div>

            <div>
              <label htmlFor="confirmacao" className="block text-sm font-body text-gavioes-white/80 mb-1">
                Repita a nova senha
              </label>
              <input
                id="confirmacao"
                type="password"
                autoComplete="new-password"
                value={confirmacao}
                onChange={(e) => setConfirmacao(e.target.value)}
                className={inputClass}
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
              {loading ? 'Salvando...' : 'Salvar nova senha'}
            </button>

            <Link to="/login" className="text-center text-sm text-gavioes-white/60 hover:text-gavioes-yellow font-body">
              Voltar ao login
            </Link>
          </form>
        )}
      </div>
    </div>
  );
}
