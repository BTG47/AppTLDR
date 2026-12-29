package com.btg47.tldr.correo

import android.app.Activity
import android.content.Context
import com.btg47.tldr.R
import com.microsoft.identity.client.AcquireTokenSilentParameters
import com.microsoft.identity.client.AuthenticationCallback
import com.microsoft.identity.client.IAuthenticationResult
import com.microsoft.identity.client.PublicClientApplication
import com.microsoft.identity.client.SignInParameters
import com.microsoft.identity.client.exception.MsalClientException
import com.microsoft.identity.client.exception.MsalDeclinedScopeException
import com.microsoft.identity.client.exception.MsalException
import com.microsoft.identity.client.exception.MsalUiRequiredException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface Cuenta {
    /** Null si nunca se ha conectado; lanza [SesionCaducada] si hay que volver a hacerlo. Fuera del hilo principal. */
    fun token(): String?

    /** La dirección con la que se inició sesión, aunque ya haya caducado. Fuera del hilo principal. */
    fun direccion(): String?

    /** Abre el inicio de sesión. Devuelve false si se canceló. */
    suspend fun conecta(pantalla: Activity): Boolean
}

/** Agrega solo offline_access: MSAL lo pide siempre. */
private val PERMISOS = listOf("Mail.ReadWrite")

/** La cuenta personal de Outlook, con MSAL. La sesión la guarda MSAL, cifrada. */
class CuentaDeMicrosoft(contexto: Context) : Cuenta {
    private val msal by lazy { PublicClientApplication.createSingleAccountPublicClientApplication(contexto, R.raw.entra) }

    override fun direccion(): String? = try {
        msal.currentAccount.currentAccount?.username
    } catch (e: MsalException) {
        throw e.falla()
    }

    override fun token(): String? = try {
        msal.currentAccount.currentAccount?.let {
            val pedido = AcquireTokenSilentParameters.Builder().withScopes(PERMISOS).forAccount(it).fromAuthority(it.authority).build()
            msal.acquireTokenSilent(pedido).accessToken
        }
    } catch (_: MsalUiRequiredException) {
        throw SesionCaducada()
    } catch (_: MsalDeclinedScopeException) {
        throw SesionCaducada()
    } catch (e: MsalException) {
        throw e.falla()
    }

    override suspend fun conecta(pantalla: Activity): Boolean {
        val yaHayCuenta = withContext(Dispatchers.IO) {
            try {
                msal.currentAccount.currentAccount != null
            } catch (e: MsalException) {
                throw e.falla()
            }
        }
        return suspendCancellableCoroutine { sigue ->
            val respuesta = object : AuthenticationCallback {
                override fun onSuccess(resultado: IAuthenticationResult) = sigue.resume(true)
                override fun onCancel() = sigue.resume(false)
                override fun onError(e: MsalException) = sigue.resumeWithException(e.falla())
            }
            val pedido = SignInParameters.builder().withActivity(pantalla).withScopes(PERMISOS).withCallback(respuesta).build()
            if (yaHayCuenta) msal.signInAgain(pedido) else msal.signIn(pedido)
        }
    }

    private fun MsalException.falla(): IOException = when (errorCode) {
        MsalClientException.DEVICE_NETWORK_NOT_AVAILABLE, MsalClientException.IO_ERROR -> IOException(this)
        else -> FallaOutlook("MSAL: $errorCode", this)
    }
}
