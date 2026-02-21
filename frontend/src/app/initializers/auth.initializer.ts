import { User } from "../models/user.model";
import { AuthService } from "../services/auth/auth.service";

export function initializeAuthWithValidation(authService: AuthService): () => Promise<void> {
    return () => {
        return new Promise((resolve, reject) => {
            const currentUser: User | null = authService.getCurrentUser();
            if (!currentUser) {
                console.log('ℹ️ Aucun utilisateur trouvé');
                authService.setInitialized(true);
                resolve();
                return;
            }

            const param = { token: currentUser.accessToken, email: currentUser.email };

            authService.validateToken(param).subscribe({
                next: (response: any) => {
                    console.log('✅ Token valide:', response);
                    authService.setInitialized(true);
                    resolve();
                },
                error: (error: any) => {
                    console.error('❌ Token invalide ou erreur de validation:', error);
                    authService.setInitialized(true);
                    resolve();
                }
            });

            setTimeout(() => {
                if (!authService.isInitialized()) {
                    console.warn('⏳ Initialisation du service d\'authentification en cours...');
                    authService.setInitialized(true);
                    resolve();
                }
            }, 1000);
        });
    };
}