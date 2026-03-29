package com.example.ondeestacionei

import android.Manifest
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// =========================================================================================
// ACTIVITY PRINCIPAL & ROTEAMENTO
// =========================================================================================

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val context = androidx.compose.ui.platform.LocalContext.current

                    // --- Gerenciamento de Estado Global ---
                    var telaAtual by remember { mutableStateOf("Splash") }
                    var listaHistorico by remember { mutableStateOf<List<String>>(emptyList()) }
                    var fotoSalva by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
                    var coordenadasSalvas by remember { mutableStateOf("") }
                    var referenciaSalva by remember { mutableStateOf("") }
                    var dataSalva by remember { mutableStateOf("") }

                    // Observador: Atualiza o histórico sempre que a tela principal é exibida
                    LaunchedEffect(telaAtual) {
                        if (telaAtual == "Home") {
                            listaHistorico = carregarHistorico(context)
                        }
                    }

                    // Inicialização: Verifica se há uma vaga ativa salva na memória
                    LaunchedEffect(Unit) {
                        val dadosSalvos = carregarLocalDoCelular(context)
                        if (dadosSalvos.isNotEmpty()) {
                            fotoSalva = dadosSalvos["foto"] as? android.graphics.Bitmap
                            coordenadasSalvas = dadosSalvos["coords"].toString()
                            referenciaSalva = dadosSalvos["ref"].toString()
                            dataSalva = dadosSalvos["data"].toString()
                            telaAtual = "Detalhes"
                        }
                    }

                    // --- Roteador Central de Telas ---
                    Crossfade(
                        targetState = telaAtual,
                        animationSpec = tween(500),
                        label = "Roteador"
                    ) { currentScreen ->
                        when (currentScreen) {
                            "Splash" -> {
                                SplashScreen(onTempoEsgotado = {
                                    if (telaAtual == "Splash") telaAtual = "Home"
                                })
                            }

                            "Home" -> {
                                HomeScreenVazia(
                                    historico = listaHistorico,
                                    localAtivoCoords = coordenadasSalvas,
                                    localAtivoData = dataSalva,
                                    onVerLocalAtivoClick = { telaAtual = "Detalhes" },
                                    onAdicionarClick = {
                                        val permissaoConcedida =
                                            androidx.core.content.ContextCompat.checkSelfPermission(
                                                context,
                                                android.Manifest.permission.ACCESS_FINE_LOCATION
                                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                        if (permissaoConcedida) telaAtual =
                                            "Salvar" else telaAtual = "Permissao"
                                    },
                                    onRestaurarHistorico = { itemSelecionado ->
                                        // Recupera vaga do histórico e a torna ativa
                                        val partes = itemSelecionado.split("|||")
                                        val rua = partes[0]
                                        val data = if (partes.size > 1) partes[1] else ""

                                        val prefs = context.getSharedPreferences(
                                            "OndeEstacioneiPrefs",
                                            android.content.Context.MODE_PRIVATE
                                        )
                                        prefs.edit().putString("coords", rua)
                                            .putString("ref", "Restaurado do histórico")
                                            .putString("data", data).apply()

                                        coordenadasSalvas = rua
                                        referenciaSalva = "Restaurado do histórico"
                                        dataSalva = data
                                        fotoSalva = null
                                    },
                                    onExcluirHistorico = { itemParaExcluir ->
                                        // Remove item permanentemente do histórico
                                        val listaAtualizada = listaHistorico.toMutableList()
                                        listaAtualizada.remove(itemParaExcluir)

                                        val prefs = context.getSharedPreferences(
                                            "OndeEstacioneiPrefs",
                                            android.content.Context.MODE_PRIVATE
                                        )
                                        prefs.edit().putString(
                                            "historico_lista",
                                            listaAtualizada.joinToString("###")
                                        ).apply()

                                        listaHistorico = listaAtualizada
                                    }
                                )
                            }

                            "Permissao" -> {
                                TelaPermissaoLocalizacao(
                                    onPermitirClick = { telaAtual = "Salvar" },
                                    onAgoraNaoClick = { telaAtual = "Home" },
                                    onErrorClick = { telaAtual = "Erro" }
                                )
                            }

                            "Salvar" -> {
                                TelaSalvarLocalizacao(
                                    onVoltarClick = { telaAtual = "Home" },
                                    onSalvarClick = { foto, coords, ref, data ->
                                        fotoSalva = foto
                                        coordenadasSalvas = coords
                                        referenciaSalva = ref
                                        dataSalva = data

                                        salvarLocalNoCelular(context, foto, coords, ref, data)
                                        telaAtual = "Sucesso"
                                    },
                                    onErrorClick = { telaAtual = "Erro" }
                                )
                            }

                            "Erro" -> {
                                TelaErroGPS(
                                    onTentarNovamenteClick = { telaAtual = "Permissao" },
                                    onVoltarClick = { telaAtual = "Home" }
                                )
                            }

                            "Sucesso" -> {
                                TelaSucesso(
                                    dataHora = dataSalva,
                                    referencia = referenciaSalva,
                                    coordenadas = coordenadasSalvas,
                                    onVerLocalClick = { telaAtual = "Detalhes" }
                                )
                            }

                            "Detalhes" -> {
                                TelaDetalhesLocal(
                                    foto = fotoSalva,
                                    coordenadas = coordenadasSalvas,
                                    referencia = referenciaSalva,
                                    data = dataSalva,
                                    onVoltarClick = { telaAtual = "Home" },
                                    onAdicionarClick = {
                                        val permissaoConcedida =
                                            androidx.core.content.ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.ACCESS_FINE_LOCATION
                                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                        if (permissaoConcedida) telaAtual =
                                            "Salvar" else telaAtual = "Permissao"
                                    },
                                    onExcluirClick = {
                                        // Arquiva a vaga no histórico antes de limpar
                                        if (coordenadasSalvas.isNotEmpty()) {
                                            val prefs = context.getSharedPreferences("OndeEstacioneiPrefs", android.content.Context.MODE_PRIVATE)
                                            val partes = coordenadasSalvas.split("|||")
                                            val rua = if (partes.size > 1) partes[1] else coordenadasSalvas
                                            val itemArquivado = "$rua|||$dataSalva"

                                            val historicoString = prefs.getString("historico_lista", "") ?: ""
                                            val listaMutavel = if (historicoString.isEmpty()) mutableListOf() else historicoString.split("###").toMutableList()

                                            if (!listaMutavel.contains(itemArquivado)) {
                                                listaMutavel.add(0, itemArquivado)
                                                if (listaMutavel.size > 5) listaMutavel.removeAt(listaMutavel.size - 1)
                                                // MUDANÇA CIRÚRGICA AQUI: Trocamos o .apply() pelo .commit()
                                                prefs.edit().putString("historico_lista", listaMutavel.joinToString("###")).commit()
                                            }
                                        }

                                        // Limpa a vaga ativa e retorna para Home
                                        fotoSalva = null
                                        coordenadasSalvas = ""
                                        dataSalva = ""
                                        referenciaSalva = ""
                                        limparLocalDoCelular(context)

                                        listaHistorico = carregarHistorico(context)
                                        telaAtual = "Home"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================================
// TELAS DA APLICAÇÃO
// =========================================================================================

@Composable
fun SplashScreen(onTempoEsgotado: () -> Unit) {
    // Delay de 3 segundos para exibir a logo
    LaunchedEffect(key1 = true) {
        delay(3000)
        onTempoEsgotado()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F8FD)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(120.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 8.dp
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Logo",
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxSize(),
                tint = Color(0xFF1E88E5)
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
        Text(
            text = "Onde Estacionei?",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Nunca mais esqueça onde\nparou seu carro",
            fontSize = 16.sp,
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(64.dp))
        LinearProgressIndicator(
            modifier = Modifier.width(150.dp),
            color = Color(0xFF1E88E5),
            trackColor = Color(0xFFE0E0E0)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenVazia(
    historico: List<String>,
    localAtivoCoords: String,
    localAtivoData: String,
    onAdicionarClick: () -> Unit,
    onVerLocalAtivoClick: () -> Unit,
    onRestaurarHistorico: (String) -> Unit,
    onExcluirHistorico: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Onde Estacionei?",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ); Text(
                        "Localize seu veículo facilmente",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                    }
                },
                navigationIcon = {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E88E5),
                        modifier = Modifier
                            .padding(8.dp)
                            .size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        floatingActionButton = {
            // O botão + só aparece se NÃO houver nenhuma vaga ativa salva!
            if (localAtivoCoords.isEmpty()) {
                FloatingActionButton(onClick = onAdicionarClick, containerColor = Color(0xFF1E88E5), shape = CircleShape) {
                    Text("+", color = Color.White, fontSize = 32.sp)
                }
            }
        },
        containerColor = Color(0xFFF4F8FD)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // --- Seção: Dashboard da Vaga Ativa ---
            if (localAtivoCoords.isNotEmpty()) {
                val partes = localAtivoCoords.split("|||")
                val rua = if (partes.size > 1) partes[1] else localAtivoCoords

                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    "Vaga Atual",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.DarkGray,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 4.dp,
                    border = BorderStroke(2.dp, Color(0xFF4CAF50)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onVerLocalAtivoClick() }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        // Componente: Minimapa animado com Radar
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE8ECEF)),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                val canvasWidth = size.width
                                val canvasHeight = size.height
                                drawLine(
                                    color = Color.White,
                                    start = androidx.compose.ui.geometry.Offset(
                                        0f,
                                        canvasHeight * 0.4f
                                    ),
                                    end = androidx.compose.ui.geometry.Offset(
                                        canvasWidth,
                                        canvasHeight * 0.4f
                                    ),
                                    strokeWidth = 14f
                                )
                                drawLine(
                                    color = Color.White,
                                    start = androidx.compose.ui.geometry.Offset(
                                        canvasWidth * 0.6f,
                                        0f
                                    ),
                                    end = androidx.compose.ui.geometry.Offset(
                                        canvasWidth * 0.6f,
                                        canvasHeight
                                    ),
                                    strokeWidth = 14f
                                )
                            }

                            val infiniteTransition =
                                androidx.compose.animation.core.rememberInfiniteTransition(label = "radar")
                            val pulseScale = infiniteTransition.animateFloat(
                                initialValue = 1f, targetValue = 3f,
                                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                    animation = tween(1500),
                                    repeatMode = androidx.compose.animation.core.RepeatMode.Restart
                                ), label = "scale"
                            )
                            val pulseAlpha = infiniteTransition.animateFloat(
                                initialValue = 0.6f, targetValue = 0f,
                                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                    animation = tween(1500),
                                    repeatMode = androidx.compose.animation.core.RepeatMode.Restart
                                ), label = "alpha"
                            )

                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = pulseScale.value; scaleY =
                                        pulseScale.value; alpha =
                                        pulseAlpha.value
                                    }
                                    .background(Color(0xFF4CAF50), shape = CircleShape)
                            )
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                rua,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.Black,
                                maxLines = 1
                            )
                            Text(localAtivoData, fontSize = 13.sp, color = Color.Gray)
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowForward,
                            contentDescription = "Ver",
                            tint = Color(0xFF4CAF50)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            } else {
                // Estado Vazio (Sem vaga ativa)
                Spacer(modifier = Modifier.height(32.dp))
                Surface(
                    modifier = Modifier.size(100.dp),
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 4.dp
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(24.dp)
                            .fillMaxSize(),
                        tint = Color(0xFF1E88E5)
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Nenhum local ativo",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Salve a localização do seu veículo agora",
                    fontSize = 15.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(32.dp))
            }

            // --- Seção: Histórico Recente (Filtro Inteligente) ---
            val partesAtivo = localAtivoCoords.split("|||")
            val ruaAtiva = if (partesAtivo.size > 1) partesAtivo[1] else localAtivoCoords

            val historicoFiltrado = historico.filter { item ->
                val partesItem = item.split("|||")
                val ruaItem = partesItem[0]
                val dataItem = if (partesItem.size > 1) partesItem[1] else ""
                // Oculta a vaga se ela for a vaga ativa no momento
                !(ruaItem == ruaAtiva && dataItem == localAtivoData)
            }

            if (historicoFiltrado.isNotEmpty()) {
                HorizontalDivider(color = Color(0xFFE0E0E0))
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    "Últimos locais estacionados",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.DarkGray,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(16.dp))

                androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(historicoFiltrado.size) { index ->
                        val itemCompleto = historicoFiltrado[index]
                        val partes = itemCompleto.split("|||")
                        val rua = partes[0]
                        val data = if (partes.size > 1) partes[1] else ""

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = Color.Gray
                                )
                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        rua,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.Black,
                                        maxLines = 1
                                    )
                                    Text(data, fontSize = 12.sp, color = Color.Gray)
                                }

                                IconButton(
                                    onClick = { onRestaurarHistorico(itemCompleto) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Restaurar",
                                        tint = Color(0xFF4CAF50)
                                    )
                                }
                                IconButton(
                                    onClick = { onExcluirHistorico(itemCompleto) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Excluir",
                                        tint = Color.Red
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (localAtivoCoords.isEmpty()) {
                // Cards Informativos caso o aplicativo esteja totalmente vazio
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ItemRecurso(icone = "📍", texto = "GPS")
                    ItemRecurso(icone = "📸", texto = "Foto")
                    ItemRecurso(icone = "🗺️", texto = "Mapa")
                }
            }
        }
    }
}

@Composable
fun TelaPermissaoLocalizacao(
    onPermitirClick: () -> Unit,
    onAgoraNaoClick: () -> Unit,
    onErrorClick: () -> Unit
) {
    // Integração com o sistema de permissões nativo do Android
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
        onResult = { isGranted -> if (isGranted) onPermitirClick() else onErrorClick() }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F8FD))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(100.dp),
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 4.dp
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Ícone Localização",
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxSize(),
                tint = Color(0xFF1E88E5)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Permissão de Localização",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Precisamos da sua localização para salvar onde você estacionou e ajudá-lo a encontrar seu veículo.",
            fontSize = 15.sp,
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))

        ItemInfoPermissao(
            icone = "📍",
            titulo = "GPS Preciso",
            descricao = "Localização exata da vaga"
        )
        Spacer(modifier = Modifier.height(12.dp))
        ItemInfoPermissao(
            icone = "🔒",
            titulo = "Privacidade",
            descricao = "Dados salvos apenas no seu dispositivo"
        )
        Spacer(modifier = Modifier.height(12.dp))
        ItemInfoPermissao(
            icone = "⚡",
            titulo = "Rápido",
            descricao = "Acesso instantâneo às informações"
        )

        Spacer(modifier = Modifier.height(40.dp))

        Button(
            onClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Permitir Localização", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = onAgoraNaoClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                "Agora não",
                fontSize = 16.sp,
                color = Color(0xFF1E88E5),
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "🔒 Seus dados de localização são armazenados apenas localmente no seu dispositivo. Nunca compartilhamos suas informações.",
            fontSize = 12.sp,
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaSalvarLocalizacao(
    onVoltarClick: () -> Unit,
    onSalvarClick: (Bitmap?, String, String, String) -> Unit,
    onErrorClick: () -> Unit
) {
    var referencia by remember { mutableStateOf("") }
    var fotoBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var textoTelaGPS by remember { mutableStateOf("Buscando endereço exato...") }
    var dadosParaSalvar by remember { mutableStateOf("") }
    var uriFotoTemp by remember { mutableStateOf<android.net.Uri?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val fusedLocationClient = remember {
        com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context)
    }

    // Launcher de Câmera em Alta Resolução
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.TakePicture(),
        onResult = { sucesso ->
            if (sucesso && uriFotoTemp != null) {
                try {
                    val inputStream = context.contentResolver.openInputStream(uriFotoTemp!!)
                    fotoBitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    )

    // Busca de GPS em Background
    LaunchedEffect(Unit) {
        if (androidx.core.app.ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            fusedLocationClient.getCurrentLocation(
                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                null
            ).addOnSuccessListener { location ->
                if (location != null) {
                    val lat = location.latitude
                    val lng = location.longitude

                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        try {
                            val geocoder =
                                android.location.Geocoder(context, java.util.Locale("pt", "BR"))

                            @Suppress("DEPRECATION")
                            val addresses = geocoder.getFromLocation(lat, lng, 1)
                            val enderecoEncontrado =
                                if (!addresses.isNullOrEmpty()) addresses[0].getAddressLine(0)
                                    ?.split(" - ")?.get(0)
                                    ?: "Endereço desconhecido" else "Endereço desconhecido"

                            textoTelaGPS = enderecoEncontrado
                            dadosParaSalvar = "$lat,$lng|||$enderecoEncontrado"
                        } catch (e: Exception) {
                            textoTelaGPS = "Lat: ${
                                String.format(
                                    java.util.Locale.US,
                                    "%.4f",
                                    lat
                                )
                            } | Lng: ${String.format(java.util.Locale.US, "%.4f", lng)}"
                            dadosParaSalvar = "$lat,$lng|||$textoTelaGPS"
                        }
                    }
                } else {
                    onErrorClick() // Sem sinal de GPS
                }
            }.addOnFailureListener { onErrorClick() }
        } else {
            textoTelaGPS = "Sem permissão de localização."
        }
    }

    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition()
    val alphaPulsante by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(1000),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Salvar Localização",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onVoltarClick) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1E88E5),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        bottomBar = {
            Box(modifier = Modifier.padding(24.dp)) {
                Button(
                    onClick = {
                        val dataFormatada = java.text.SimpleDateFormat(
                            "dd 'de' MMMM 'de' yyyy 'às' HH:mm",
                            java.util.Locale("pt", "BR")
                        ).format(java.util.Date())
                        onSalvarClick(fotoBitmap, dadosParaSalvar, referencia, dataFormatada)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Salvar Localização", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        containerColor = Color(0xFFF4F8FD)
    ) { paddingValues ->
        Column(modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E88E5),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        "Salvar Localização",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color.Black
                    )
                    Text("Registre onde estacionou", fontSize = 14.sp, color = Color.Gray)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFE8F5E9),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFF4CAF50)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = textoTelaGPS,
                        fontSize = 14.sp,
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.Medium,
                        modifier = if (textoTelaGPS.contains("Buscando")) Modifier.graphicsLayer(
                            alpha = alphaPulsante
                        ) else Modifier
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "Setor / Andar / Referência ",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                ); Text("(opcional)", fontSize = 12.sp, color = Color.Gray)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = referencia,
                onValueChange = { referencia = it },
                placeholder = { Text("Ex: Setor A - Piso 2", color = Color.LightGray) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = Color.White,
                    focusedContainerColor = Color.White,
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = Color(0xFF1E88E5)
                )
            )
            Spacer(modifier = Modifier.height(24.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "Foto da Vaga ",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                ); Text("(recomendado)", fontSize = 12.sp, color = Color.Gray)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                shadowElevation = 2.dp,
                onClick = {
                    val arquivoTemp = java.io.File(context.cacheDir, "foto_alta_resolucao.jpg")
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.provider",
                        arquivoTemp
                    )
                    uriFotoTemp = uri
                    cameraLauncher.launch(uri)
                }) {
                if (fotoBitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = fotoBitmap!!.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF1E88E5),
                            modifier = Modifier.size(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "Tirar Foto",
                            color = Color(0xFF1E88E5),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text("Registre a vaga para facilitar", color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaSucesso(
    onVerLocalClick: () -> Unit,
    dataHora: String,
    referencia: String,
    coordenadas: String
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Onde Estacionei?",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ); Text(
                        "Localize seu veículo facilmente",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                    }
                },
                navigationIcon = {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E88E5),
                        modifier = Modifier
                            .padding(8.dp)
                            .size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            Box(modifier = Modifier.padding(24.dp)) {
                Button(
                    onClick = onVerLocalClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ver Local", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        containerColor = Color(0xFFF4F8FD)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))
            Surface(
                modifier = Modifier.size(120.dp),
                shape = CircleShape,
                color = Color(0xFFE8F5E9)
            ) {
                Surface(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxSize(),
                    shape = CircleShape,
                    color = Color(0xFF4CAF50),
                    shadowElevation = 4.dp
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Sucesso",
                        tint = Color.White,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "Local salvo com sucesso!",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Sua localização foi registrada. Você pode consultá-la a qualquer momento.",
                fontSize = 15.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth(),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    ItemDetalheSalvo(
                        icone = "🕒",
                        corFundo = Color(0xFFE3F2FD),
                        titulo = "Salvo em",
                        valor = dataHora
                    )
                    HorizontalDivider(
                        color = Color(0xFFF0F0F0),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                    ItemDetalheSalvo(
                        icone = "🧭",
                        corFundo = Color(0xFFFFF3E0),
                        titulo = "Referência",
                        valor = if (referencia.isEmpty()) "Não informada" else referencia
                    )
                    HorizontalDivider(
                        color = Color(0xFFF0F0F0),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                    ItemDetalheSalvo(
                        icone = "📍",
                        corFundo = Color(0xFFE8F5E9),
                        titulo = "Coordenadas GPS",
                        valor = coordenadas
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaDetalhesLocal(
    foto: android.graphics.Bitmap?,
    coordenadas: String,
    referencia: String,
    data: String,
    onVoltarClick: () -> Unit,
    onAdicionarClick: () -> Unit,
    onExcluirClick: () -> Unit
) {
    val partes = coordenadas.split("|||")
    val latLngRaw = partes[0]
    val enderecoVisivel = if (partes.size > 1) partes[1] else coordenadas
    val context = androidx.compose.ui.platform.LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Onde Estacionei?",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ); Text(
                        "Localize seu veículo facilmente",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onVoltarClick) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Voltar",
                            tint = Color.Black
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        floatingActionButton = {
            // Vazio! Sem botão de adicionar aqui, pois a vaga já está ativa.
        },
        containerColor = Color(0xFFF4F8FD)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(Color.DarkGray)
                    ) {
                        if (foto != null) {
                            androidx.compose.foundation.Image(
                                bitmap = foto.asImageBitmap(),
                                contentDescription = "Foto do local",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF4CAF50),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Local ativo",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(20.dp)) {
                        ItemInfoDetalhe(
                            icone = "📍",
                            corFundo = Color(0xFFE3F2FD),
                            titulo = "Endereço aproximado",
                            linha1 = enderecoVisivel,
                            linha2 = ""
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        ItemInfoDetalhe(
                            icone = "🕒",
                            corFundo = Color(0xFFFFF3E0),
                            titulo = "Data e horário",
                            linha1 = data,
                            linha2 = ""
                        )

                        if (referencia.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(20.dp))
                            ItemInfoDetalhe(
                                icone = "🧭",
                                corFundo = Color(0xFFF3E5F5),
                                titulo = "Setor / Referência",
                                linha1 = referencia,
                                linha2 = ""
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(32.dp))

            // Ação: Abrir no Google Maps
            Button(
                onClick = {
                    try {
                        val coordsSeparadas = latLngRaw.split(",")
                        if (coordsSeparadas.size >= 2) {
                            val uri =
                                android.net.Uri.parse("geo:0,0?q=${coordsSeparadas[0]},${coordsSeparadas[1]}(O+meu+carro)")
                            val mapIntent =
                                android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                            mapIntent.setPackage("com.google.android.apps.maps")
                            context.startActivity(mapIntent)
                        }
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            "Não foi possível abrir o mapa.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
                shape = RoundedCornerShape(12.dp)
            ) { Text("🚗 Me levar até o carro", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Spacer(modifier = Modifier.height(16.dp))

            // Ação: Compartilhar no WhatsApp
            OutlinedButton(
                onClick = {
                    val linkMaps = "http://maps.google.com/maps?q=$latLngRaw"
                    var textoShare =
                        "📍 *Onde Estacionei?*\n\nEndereço: $enderecoVisivel\nData: $data\n"
                    if (referencia.isNotEmpty()) textoShare += "Referência: $referencia\n"
                    textoShare += "\n🗺️ Veja no mapa: $linkMaps"

                    val sendIntent = android.content.Intent().apply {
                        action = android.content.Intent.ACTION_SEND; putExtra(
                        android.content.Intent.EXTRA_TEXT,
                        textoShare
                    ); type = "text/plain"
                    }
                    context.startActivity(
                        android.content.Intent.createChooser(
                            sendIntent,
                            "Compartilhar localização"
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF1E88E5))
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    tint = Color(0xFF1E88E5),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Compartilhar Local",
                    fontSize = 16.sp,
                    color = Color(0xFF1E88E5),
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // Ação: Concluir (Encontrei o veículo)
            Button(
                onClick = onExcluirClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
            ) {
                Text(
                    "Encontrei meu veículo!",
                    fontSize = 16.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaErroGPS(onTentarNovamenteClick: () -> Unit, onVoltarClick: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Onde Estacionei?",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ); Text(
                        "Localize seu veículo facilmente",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                    }
                },
                navigationIcon = {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E88E5),
                        modifier = Modifier
                            .padding(8.dp)
                            .size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color(0xFFF8FAFD)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(40.dp))
            Surface(
                shape = CircleShape,
                color = Color(0xFFFFF0F0),
                modifier = Modifier.size(120.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFFE53935),
                        modifier = Modifier.size(48.dp)
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(24.dp)
                            .size(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = Color(0xFFE53935),
                            modifier = Modifier.padding(2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "Não foi possível obter sua localização",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Verifique se o GPS está ativado e se você está em uma área com boa cobertura de sinal.",
                fontSize = 14.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(32.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "O que fazer:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(
                                8.dp
                            ), color = Color(0xFFE3F2FD), modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFFE53935),
                                modifier = Modifier.padding(8.dp)
                            )
                        }; Spacer(modifier = Modifier.width(12.dp)); Text(
                        "Ative o GPS nas configurações",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = Color(0xFFF0F0F0)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(
                                8.dp
                            ), color = Color(0xFFFFF3E0), modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Color(0xFFF57C00),
                                modifier = Modifier.padding(8.dp)
                            )
                        }; Spacer(modifier = Modifier.width(12.dp)); Text(
                        "Vá para uma área aberta",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = Color(0xFFF0F0F0)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(
                                8.dp
                            ), color = Color(0xFFE8F5E9), modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color(0xFF388E3C),
                                modifier = Modifier.padding(8.dp)
                            )
                        }; Spacer(modifier = Modifier.width(12.dp)); Text(
                        "Reinicie o aplicativo",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = onTentarNovamenteClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tentar novamente", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onVoltarClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Voltar à tela inicial",
                    color = Color(0xFF1E88E5),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// =========================================================================================
// COMPONENTES AUXILIARES (UI)
// =========================================================================================

@Composable
fun ItemRecurso(icone: String, texto: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        modifier = Modifier.size(80.dp),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = icone, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = texto, fontSize = 12.sp, color = Color.Gray)
        }
    }
}

@Composable
fun ItemInfoPermissao(icone: String, titulo: String, descricao: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text = icone, fontSize = 24.sp); Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = titulo,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.Black
                ); Text(text = descricao, fontSize = 14.sp, color = Color.Gray)
            }
        }
    }
}

@Composable
fun ItemDetalheSalvo(icone: String, corFundo: Color, titulo: String, valor: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = corFundo,
            modifier = Modifier.size(40.dp)
        ) { Box(contentAlignment = Alignment.Center) { Text(icone, fontSize = 20.sp) } }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(titulo, fontSize = 12.sp, color = Color.Gray); Text(
            valor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        }
    }
}

@Composable
fun ItemInfoDetalhe(
    icone: String,
    corFundo: Color,
    titulo: String,
    linha1: String,
    linha2: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = corFundo,
            modifier = Modifier.size(40.dp)
        ) { Box(contentAlignment = Alignment.Center) { Text(icone, fontSize = 20.sp) } }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(titulo, fontSize = 12.sp, color = Color.Gray)
            Text(linha1, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            if (linha2.isNotEmpty()) Text(linha2, fontSize = 14.sp, color = Color.Gray)
        }
    }
}

// =========================================================================================
// FUNÇÕES DE PERSISTÊNCIA DE DADOS (SharedPreferences e Arquivos)
// =========================================================================================

fun salvarLocalNoCelular(
    context: android.content.Context,
    bitmap: android.graphics.Bitmap?,
    coords: String,
    ref: String,
    data: String
) {
    val prefs =
        context.getSharedPreferences("OndeEstacioneiPrefs", android.content.Context.MODE_PRIVATE)

    // 1. Salva os dados do estacionamento ativo
    prefs.edit().apply {
        putString("coords", coords)
        putString("ref", ref)
        putString("data", data)
        apply()
    }

    // 2. Salva a foto em alta resolução no armazenamento local do app
    if (bitmap != null) {
        val file = java.io.File(context.filesDir, "foto_vaga.jpg")
        val out = java.io.FileOutputStream(file)
        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 100, out)
        out.flush()
        out.close()
    }
}

fun carregarLocalDoCelular(context: android.content.Context): Map<String, Any?> {
    val prefs =
        context.getSharedPreferences("OndeEstacioneiPrefs", android.content.Context.MODE_PRIVATE)
    val coords = prefs.getString("coords", "") ?: ""

    if (coords.isEmpty()) return emptyMap()

    val ref = prefs.getString("ref", "") ?: ""
    val data = prefs.getString("data", "") ?: ""
    val file = java.io.File(context.filesDir, "foto_vaga.jpg")
    val bitmap =
        if (file.exists()) android.graphics.BitmapFactory.decodeFile(file.absolutePath) else null

    return mapOf("coords" to coords, "ref" to ref, "data" to data, "foto" to bitmap)
}

fun limparLocalDoCelular(context: android.content.Context) {
    // Remove apenas as chaves da vaga ativa, mantendo o histórico intocado
    context.getSharedPreferences("OndeEstacioneiPrefs", android.content.Context.MODE_PRIVATE).edit()
        .remove("coords")
        .remove("ref")
        .remove("data")
        .apply()

    val file = java.io.File(context.filesDir, "foto_vaga.jpg")
    if (file.exists()) file.delete()
}

fun carregarHistorico(context: android.content.Context): List<String> {
    val historicoString =
        context.getSharedPreferences("OndeEstacioneiPrefs", android.content.Context.MODE_PRIVATE)
            .getString("historico_lista", "") ?: ""
    return if (historicoString.isEmpty()) emptyList() else historicoString.split("###")
}