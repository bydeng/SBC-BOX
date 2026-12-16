package io.singbox.compose.core

import android.net.DnsResolver
import android.net.Network
import android.os.Build
import android.os.CancellationSignal
import android.system.ErrnoException
import androidx.annotation.RequiresApi
import io.nekohasekai.libbox.ExchangeContext
import io.nekohasekai.libbox.Func
import io.nekohasekai.libbox.LocalDNSTransport
import java.net.InetAddress
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

/**
 * Routes "local" DNS through Android's per-network resolver so private DNS
 * and the physical default network are respected instead of relying on the
 * native process resolver.
 */
internal class AndroidLocalDnsResolver(
    private val networkProvider: () -> Network?,
) : LocalDNSTransport {
    private val executor = Dispatchers.IO.asExecutor()

    // libbox 1.14.9's raw response path yields empty answers for platform
    // transports. Use the Lookup path instead, which resolves A/AAAA directly
    // through Android's per-network DnsResolver on the physical network.
    override fun raw(): Boolean = false

    override fun exchange(context: ExchangeContext, message: ByteArray) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            context.errorCode(RCODE_SERVFAIL)
            return
        }
        val network = networkProvider() ?: run {
            context.errorCode(RCODE_SERVFAIL)
            return
        }
        exchangeQ(context, network, message)
    }

    override fun lookup(context: ExchangeContext, network: String, domain: String) {
        val defaultNetwork = networkProvider() ?: run {
            context.errorCode(RCODE_SERVFAIL)
            return
        }
        executor.execute {
            try {
                val host = domain.trimEnd('.')
                val addresses = defaultNetwork.getAllByName(host)
                    .mapNotNull { it.hostAddress }
                if (addresses.isEmpty()) {
                    context.errorCode(RCODE_NXDOMAIN)
                } else {
                    context.success(addresses.joinToString("\n"))
                }
            } catch (_: UnknownHostException) {
                context.errorCode(RCODE_NXDOMAIN)
            } catch (_: Throwable) {
                context.errorCode(RCODE_SERVFAIL)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun exchangeQ(
        exchangeContext: ExchangeContext,
        network: Network,
        message: ByteArray,
    ) {
        val signal = CancellationSignal()
        exchangeContext.onCancel(object : Func {
            override fun invoke() {
                signal.cancel()
            }
        })
        val callback = object : DnsResolver.Callback<ByteArray> {
            override fun onAnswer(answer: ByteArray, rcode: Int) {
                if (rcode == 0) {
                    exchangeContext.rawSuccess(answer)
                } else {
                    exchangeContext.errorCode(rcode)
                }
            }

            override fun onError(error: DnsResolver.DnsException) {
                val cause = error.cause
                if (cause is ErrnoException) {
                    exchangeContext.errnoCode(cause.errno)
                } else {
                    exchangeContext.errorCode(RCODE_SERVFAIL)
                }
            }
        }
        DnsResolver.getInstance().rawQuery(
            network,
            message,
            DnsResolver.FLAG_NO_RETRY,
            executor,
            signal,
            callback,
        )
    }

    private companion object {
        const val RCODE_SERVFAIL = 2
        const val RCODE_NXDOMAIN = 3
    }
}
