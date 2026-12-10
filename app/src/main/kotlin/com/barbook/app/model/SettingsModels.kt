package com.barbook.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String) {
    DARK("Studio dark"),
    LIGHT("Cotton light"),
    SYSTEM("System")
}

@Serializable
enum class EditorFont(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono")
}

@Serializable
enum class LineSpacingMode(val label: String, val multiplier: Float) {
    COMPACT("Compact", 1.45f),
    NORMAL("Normal", 1.65f),
    AIRY("Airy", 1.9f)
}

@Serializable
enum class AiProviderTier(val label: String) {
    FRONTIER("Frontier"),
    MODEL_LABS("Model labs"),
    INFERENCE("Fast clouds"),
    ROUTERS("Routers & hubs"),
    LOCAL("Local & custom")
}

enum class AiWireProtocol {
    OPENAI_COMPATIBLE,
    ANTHROPIC,
    AZURE_OPENAI
}

@Serializable
enum class AiProvider(
    val label: String,
    val tier: AiProviderTier,
    val tagline: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val suggestedModels: List<String>,
    val keyHint: String,
    val protocol: AiWireProtocol = AiWireProtocol.OPENAI_COMPATIBLE,
    val requiresApiKey: Boolean = true,
    val urlTemplateNote: String? = null
) {
    // --- Frontier labs ---
    OPENAI(
        label = "OpenAI",
        tier = AiProviderTier.FRONTIER,
        tagline = "GPT-6.2 Astra, Sol, Terra & Luna",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-6.2-sol",
        suggestedModels = listOf(
            "gpt-6.2-astra",
            "gpt-6.2-sol",
            "gpt-6.1-terra",
            "gpt-6-luna"
        ),
        keyHint = "sk-..."
    ),
    ANTHROPIC(
        label = "Anthropic",
        tier = AiProviderTier.FRONTIER,
        tagline = "Claude 5.5 Opus, Sonnet, Haiku & Fable",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-sonnet-5-5",
        suggestedModels = listOf(
            "claude-opus-5-5",
            "claude-sonnet-5-5",
            "claude-haiku-5-5",
            "claude-fable-5-2",
            "claude-opus-4-6",
            "claude-sonnet-4-6",
            "claude-haiku-4-5"
        ),
        keyHint = "sk-ant-...",
        protocol = AiWireProtocol.ANTHROPIC
    ),
    GEMINI(
        label = "Google Gemini",
        tier = AiProviderTier.FRONTIER,
        tagline = "Gemini 4 & 3.8 Flash via OpenAI API",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        defaultModel = "gemini-4-hydrogen",
        suggestedModels = listOf(
            "gemini-4-neon",
            "gemini-4-hydrogen",
            "gemini-4-carbon",
            "gemini-3.8-flash",
            "gemini-3.6-flash",
            "gemini-3.1-flash-lite",
            "gemini-flash-latest"
        ),
        keyHint = "AIza..."
    ),
    XAI(
        label = "xAI (Grok)",
        tier = AiProviderTier.FRONTIER,
        tagline = "Grok 4.7 frontier & 4.x series",
        defaultBaseUrl = "https://api.x.ai/v1",
        defaultModel = "grok-4.7",
        suggestedModels = listOf(
            "grok-4.7",
            "grok-4.6",
            "grok-4.5",
            "grok-4.3",
            "grok-4-latest"
        ),
        keyHint = "xai-..."
    ),
    DEEPSEEK(
        label = "DeepSeek",
        tier = AiProviderTier.FRONTIER,
        tagline = "DeepSeek-V4 Pro & high-speed Flash",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-v4-pro",
        suggestedModels = listOf(
            "deepseek-v4-pro",
            "deepseek-flash",
            "deepseek-chat",
            "deepseek-reasoner"
        ),
        keyHint = "sk-..."
    ),
    MISTRAL(
        label = "Mistral AI",
        tier = AiProviderTier.FRONTIER,
        tagline = "Mistral Large, Medium, Small & Ministral",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultModel = "mistral-large-latest",
        suggestedModels = listOf(
            "mistral-large-latest",
            "mistral-medium-latest",
            "mistral-small-latest",
            "ministral-14b-latest",
            "ministral-8b-latest",
            "codestral-latest"
        ),
        keyHint = "Mistral API key"
    ),

    // --- Major & mid-tier model labs ---
    QWEN(
        label = "Alibaba Qwen",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Qwen 3.8 & 3.7 via Model Studio",
        defaultBaseUrl = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1",
        defaultModel = "qwen3.8-max",
        suggestedModels = listOf(
            "qwen3.8-max",
            "qwen3.8-flash",
            "qwen3.7-plus",
            "qwen3.7-flash"
        ),
        keyHint = "sk-...",
        urlTemplateNote = "International endpoint. Mainland China uses https://dashscope.aliyuncs.com/compatible-mode/v1."
    ),
    MOONSHOT(
        label = "Moonshot (Kimi)",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Kimi K3.1 Pro, K3 & K2.7",
        defaultBaseUrl = "https://api.moonshot.ai/v1",
        defaultModel = "kimi-k3.1-pro",
        suggestedModels = listOf(
            "kimi-k3.1-pro",
            "kimi-k3",
            "kimi-k2.7"
        ),
        keyHint = "sk-...",
        urlTemplateNote = "Global endpoint. Mainland China uses https://api.moonshot.cn/v1."
    ),
    ZAI(
        label = "Z.ai (GLM)",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Zhipu GLM-5.3, GLM-5 & Flash",
        defaultBaseUrl = "https://api.z.ai/api/paas/v4",
        defaultModel = "glm-5.3",
        suggestedModels = listOf(
            "glm-5.3",
            "glm-5",
            "glm-4.7-flash"
        ),
        keyHint = "Z.ai API key",
        urlTemplateNote = "Global endpoint. Mainland China uses https://open.bigmodel.cn/api/paas/v4."
    ),
    MINIMAX(
        label = "MiniMax",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "MiniMax M4 & M3.1 Flash",
        defaultBaseUrl = "https://api.minimax.io/v1",
        defaultModel = "MiniMax-M4",
        suggestedModels = listOf(
            "MiniMax-M4",
            "MiniMax-M3.1-Flash",
            "MiniMax-M3"
        ),
        keyHint = "MiniMax API key",
        urlTemplateNote = "Global endpoint. Mainland China uses https://api.minimaxi.com/v1."
    ),
    COHERE(
        label = "Cohere",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Command A & R compatibility API",
        defaultBaseUrl = "https://api.cohere.ai/compatibility/v1",
        defaultModel = "command-a-plus-05-2026",
        suggestedModels = listOf(
            "command-a-plus-05-2026",
            "command-a-03-2025",
            "command-r-plus",
            "command-r"
        ),
        keyHint = "Cohere API key"
    ),
    PERPLEXITY(
        label = "Perplexity",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Orchestrator chat-completions API",
        defaultBaseUrl = "https://api.perplexity.ai/orchestrator/v1",
        defaultModel = "perplexity/glm-5.3",
        suggestedModels = listOf(
            "perplexity/glm-5.3",
            "sonar-pro",
            "sonar"
        ),
        keyHint = "pplx-...",
        urlTemplateNote = "Uses Perplexity Orchestrator for Chat Completions. Tap Fetch models for active catalog IDs."
    ),
    UPSTAGE(
        label = "Upstage (Solar)",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Solar Pro 4 & Decide series",
        defaultBaseUrl = "https://api.upstage.ai/v1",
        defaultModel = "solar-pro-4",
        suggestedModels = listOf(
            "solar-pro-4",
            "solar-decide",
            "solar-decide-flash",
            "solar-pro"
        ),
        keyHint = "up_..."
    ),
    STEPFUN(
        label = "StepFun",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Step 5 & 3.7 Flash models",
        defaultBaseUrl = "https://api.stepfun.ai/v1",
        defaultModel = "step-5",
        suggestedModels = listOf(
            "step-5",
            "step-5-preview",
            "step-3.7-flash",
            "step-3.5-flash"
        ),
        keyHint = "StepFun API key",
        urlTemplateNote = "Global endpoint. Mainland China uses https://api.stepfun.com/v1."
    ),
    XIAOMI_MIMO(
        label = "Xiaomi MiMo",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "MiMo open-platform chat API",
        defaultBaseUrl = "https://mimo.mi.com/v1",
        defaultModel = "mimo-v2.6-pro",
        suggestedModels = listOf(
            "mimo-v2.6-pro",
            "mimo-v2.6-flash"
        ),
        keyHint = "MiMo API key",
        urlTemplateNote = "Tap Fetch models to confirm exact model slugs for your account region."
    ),
    INCEPTION(
        label = "Inception",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Mercury diffusion LLMs (ultra-fast)",
        defaultBaseUrl = "https://api.inceptionlabs.ai/v1",
        defaultModel = "mercury-3",
        suggestedModels = listOf(
            "mercury-3",
            "mercury-2.5",
            "mercury-2",
            "mercury-edit-2"
        ),
        keyHint = "sk_..."
    ),
    REKA(
        label = "Reka AI",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Reka Flash 3, Edge & curated routes",
        defaultBaseUrl = "https://api.reka.ai/v1",
        defaultModel = "reka-flash-3",
        suggestedModels = listOf(
            "reka-flash-3",
            "reka-edge-2603"
        ),
        keyHint = "Reka API key"
    ),
    AI21(
        label = "AI21 Labs",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Jamba hybrid Mamba-Transformer",
        defaultBaseUrl = "https://api.ai21.com/studio/v1",
        defaultModel = "jamba-1.5-large",
        suggestedModels = listOf(
            "jamba-1.5-large",
            "jamba-1.5-mini"
        ),
        keyHint = "AI21 API key"
    ),
    ARCEE(
        label = "Arcee AI",
        tier = AiProviderTier.MODEL_LABS,
        tagline = "Domain SLMs & auto model router",
        defaultBaseUrl = "https://models.arcee.ai/v1",
        defaultModel = "auto",
        suggestedModels = listOf("auto"),
        keyHint = "Arcee API key",
        urlTemplateNote = "Tap Fetch models to load available Arcee models for your key."
    ),

    // --- Fast & serverless open-weight inference clouds ---
    GROQ(
        label = "Groq",
        tier = AiProviderTier.INFERENCE,
        tagline = "LPU low-latency open-weight hosting",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "openai/gpt-oss-120b",
        suggestedModels = listOf(
            "openai/gpt-oss-120b",
            "openai/gpt-oss-20b",
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant"
        ),
        keyHint = "gsk_..."
    ),
    TOGETHER(
        label = "Together AI",
        tier = AiProviderTier.INFERENCE,
        tagline = "100+ serverless open-weight models",
        defaultBaseUrl = "https://api.together.xyz/v1",
        defaultModel = "deepseek-ai/DeepSeek-V4.1-Flash",
        suggestedModels = listOf(
            "deepseek-ai/DeepSeek-V4.1-Flash",
            "zai-org/GLM-5.3",
            "Qwen/Qwen3.8-27B",
            "meta-models/Muse-Glimmer-30B",
            "nvidia/NVIDIA-Nemotron-3.5-Super-VL-120B-A12B"
        ),
        keyHint = "tgp_v1_..."
    ),
    FIREWORKS(
        label = "Fireworks AI",
        tier = AiProviderTier.INFERENCE,
        tagline = "Low-TTFT serverless GPU catalog",
        defaultBaseUrl = "https://api.fireworks.ai/inference/v1",
        defaultModel = "accounts/fireworks/models/deepseek-v4p1-flash",
        suggestedModels = listOf(
            "accounts/fireworks/models/deepseek-v4p1-flash",
            "accounts/fireworks/models/kimi-k3p1-pro",
            "accounts/fireworks/models/glm-5p3-flash",
            "accounts/fireworks/models/glm-5p3",
            "accounts/fireworks/models/nemotron-3-ultra-bf16"
        ),
        keyHint = "fw_..."
    ),
    CEREBRAS(
        label = "Cerebras",
        tier = AiProviderTier.INFERENCE,
        tagline = "Wafer-scale high-throughput silicon",
        defaultBaseUrl = "https://api.cerebras.ai/v1",
        defaultModel = "gpt-oss-120b",
        suggestedModels = listOf(
            "gpt-oss-120b",
            "qwen-3.8-27b",
            "zai-glm-4.7"
        ),
        keyHint = "csk-..."
    ),
    SAMBANOVA(
        label = "SambaNova",
        tier = AiProviderTier.INFERENCE,
        tagline = "Fast RDU inference for large context",
        defaultBaseUrl = "https://api.sambanova.ai/v1",
        defaultModel = "GLM-5.3",
        suggestedModels = listOf(
            "GLM-5.3",
            "gpt-oss-120b",
            "gemma-4-31B-it",
            "Meta-Llama-3.3-70B-Instruct",
            "DeepSeek-V3.1"
        ),
        keyHint = "SambaNova API key"
    ),
    DEEPINFRA(
        label = "DeepInfra",
        tier = AiProviderTier.INFERENCE,
        tagline = "Low-cost pay-per-token open weights",
        defaultBaseUrl = "https://api.deepinfra.com/v1/openai",
        defaultModel = "deepseek-ai/DeepSeek-V4-Flash-0731",
        suggestedModels = listOf(
            "deepseek-ai/DeepSeek-V4-Pro-0813",
            "deepseek-ai/DeepSeek-V4-Flash-0731",
            "moonshotai/Kimi-K3",
            "zai-org/GLM-5.2",
            "meta-llama/Meta-Llama-3.1-70B-Instruct"
        ),
        keyHint = "DeepInfra API token"
    ),
    NEBIUS(
        label = "Nebius",
        tier = AiProviderTier.INFERENCE,
        tagline = "Nebius Token Factory GPU hosting",
        defaultBaseUrl = "https://api.tokenfactory.nebius.com/v1",
        defaultModel = "deepseek-ai/DeepSeek-V4.1-Flash",
        suggestedModels = listOf(
            "deepseek-ai/DeepSeek-V4.1-Flash",
            "zai-org/GLM-5.3",
            "Qwen/Qwen3.8-27B"
        ),
        keyHint = "Nebius API key",
        urlTemplateNote = "Tap Fetch models to refresh active Token Factory endpoints."
    ),
    SILICONFLOW(
        label = "SiliconFlow",
        tier = AiProviderTier.INFERENCE,
        tagline = "Fast DeepSeek, Qwen & GLM cloud",
        defaultBaseUrl = "https://api.siliconflow.com/v1",
        defaultModel = "deepseek-ai/DeepSeek-V4.1-Flash",
        suggestedModels = listOf(
            "deepseek-ai/DeepSeek-V4.1-Flash",
            "zai-org/GLM-5.3",
            "Qwen/Qwen3.8-27B"
        ),
        keyHint = "sk-...",
        urlTemplateNote = "Global endpoint. Mainland China uses https://api.siliconflow.cn/v1."
    ),
    NOVITA(
        label = "Novita AI",
        tier = AiProviderTier.INFERENCE,
        tagline = "Serverless open-source LLM API",
        defaultBaseUrl = "https://api.novita.ai/v3/openai",
        defaultModel = "deepseek/deepseek-v4.1-flash",
        suggestedModels = listOf(
            "deepseek/deepseek-v4.1-flash",
            "zai-org/glm-5.3",
            "qwen/qwen3.8-27b"
        ),
        keyHint = "sk_..."
    ),
    HYPERBOLIC(
        label = "Hyperbolic",
        tier = AiProviderTier.INFERENCE,
        tagline = "Open-access GPU inference network",
        defaultBaseUrl = "https://api.hyperbolic.xyz/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct",
        suggestedModels = listOf(
            "meta-llama/Llama-3.3-70B-Instruct",
            "Qwen/Qwen3.8-27B",
            "deepseek-ai/DeepSeek-V4.1-Flash"
        ),
        keyHint = "Hyperbolic API key"
    ),
    CHUTES(
        label = "Chutes",
        tier = AiProviderTier.INFERENCE,
        tagline = "Serverless distributed LLM hosting",
        defaultBaseUrl = "https://llm.chutes.ai/v1",
        defaultModel = "deepseek-ai/DeepSeek-V4.1-Flash",
        suggestedModels = listOf(
            "deepseek-ai/DeepSeek-V4.1-Flash",
            "zai-org/GLM-5.3",
            "Qwen/Qwen3.8-27B"
        ),
        keyHint = "cpk_..."
    ),
    FEATHERLESS(
        label = "Featherless AI",
        tier = AiProviderTier.INFERENCE,
        tagline = "Thousands of hosted Hugging Face LLMs",
        defaultBaseUrl = "https://api.featherless.ai/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct",
        suggestedModels = listOf(
            "meta-llama/Llama-3.3-70B-Instruct",
            "Qwen/Qwen3.8-27B"
        ),
        keyHint = "rc_..."
    ),
    VENICE(
        label = "Venice AI",
        tier = AiProviderTier.INFERENCE,
        tagline = "Private, zero-retention & uncensored",
        defaultBaseUrl = "https://api.venice.ai/api/v1",
        defaultModel = "venice-uncensored-1-2",
        suggestedModels = listOf(
            "venice-uncensored-1-2",
            "deepseek-v4-1-flash-1017-uncensored"
        ),
        keyHint = "Venice API key"
    ),
    SYNTHETIC(
        label = "Synthetic",
        tier = AiProviderTier.INFERENCE,
        tagline = "Privacy-first open-weight hosting",
        defaultBaseUrl = "https://api.synthetic.new/openai/v1",
        defaultModel = "hf:deepseek-ai/DeepSeek-V4.1-Flash",
        suggestedModels = listOf(
            "hf:deepseek-ai/DeepSeek-V4.1-Flash",
            "hf:zai-org/GLM-5.3"
        ),
        keyHint = "syn_..."
    ),
    BASETEN(
        label = "Baseten",
        tier = AiProviderTier.INFERENCE,
        tagline = "Managed Model APIs & dedicated pods",
        defaultBaseUrl = "https://inference.baseten.co/v1",
        defaultModel = "deepseek-ai/DeepSeek-V4.1-Flash",
        suggestedModels = listOf(
            "deepseek-ai/DeepSeek-V4.1-Flash",
            "zai-org/GLM-5.3"
        ),
        keyHint = "Baseten API key",
        urlTemplateNote = "Shared Model APIs endpoint. Dedicated models use https://model-<id>.baseten.co/production/v1."
    ),
    PARASAIL(
        label = "Parasail",
        tier = AiProviderTier.INFERENCE,
        tagline = "Serverless & dedicated GPU inference",
        defaultBaseUrl = "https://api.parasail.io/v1",
        defaultModel = "parasail-deepseek-v4",
        suggestedModels = listOf("parasail-deepseek-v4"),
        keyHint = "psk-...",
        urlTemplateNote = "Tap Fetch models to load active serverless deployments."
    ),
    LAMBDA(
        label = "Lambda",
        tier = AiProviderTier.INFERENCE,
        tagline = "Lambda cloud inference endpoints",
        defaultBaseUrl = "https://api.lambda.ai/v1",
        defaultModel = "llama-3.3-70b-instruct-fp8",
        suggestedModels = listOf("llama-3.3-70b-instruct-fp8"),
        keyHint = "secret_...",
        urlTemplateNote = "Tap Fetch models to pick from active Lambda models."
    ),
    FRIENDLI(
        label = "FriendliAI",
        tier = AiProviderTier.INFERENCE,
        tagline = "Optimized serverless open models",
        defaultBaseUrl = "https://api.friendli.ai/serverless/v1",
        defaultModel = "meta-llama-3.3-70b-instruct",
        suggestedModels = listOf("meta-llama-3.3-70b-instruct"),
        keyHint = "flp_...",
        urlTemplateNote = "Tap Fetch models to load available Friendli serverless slugs."
    ),
    SCALEWAY(
        label = "Scaleway AI",
        tier = AiProviderTier.INFERENCE,
        tagline = "European sovereign Generative APIs",
        defaultBaseUrl = "https://api.scaleway.ai/v1",
        defaultModel = "llama-3.3-70b-instruct",
        suggestedModels = listOf(
            "llama-3.3-70b-instruct",
            "mistral-small-3.2-24b-instruct-2506"
        ),
        keyHint = "Scaleway secret key"
    ),
    OVHCLOUD(
        label = "OVHcloud AI",
        tier = AiProviderTier.INFERENCE,
        tagline = "EU GDPR-compliant AI Endpoints",
        defaultBaseUrl = "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1",
        defaultModel = "Meta-Llama-3_3-70B-Instruct",
        suggestedModels = listOf(
            "Meta-Llama-3_3-70B-Instruct",
            "Mistral-Small-3.2-24B-Instruct-2506"
        ),
        keyHint = "OVHcloud AI token"
    ),
    IONOS(
        label = "IONOS AI Hub",
        tier = AiProviderTier.INFERENCE,
        tagline = "German-hosted managed open models",
        defaultBaseUrl = "https://openai.inference.de-txl.ionos.com/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct",
        suggestedModels = listOf("meta-llama/Llama-3.3-70B-Instruct"),
        keyHint = "IONOS API token"
    ),
    INFOMANIAK(
        label = "Infomaniak AI",
        tier = AiProviderTier.INFERENCE,
        tagline = "Swiss sovereign open-weight hosting",
        defaultBaseUrl = "https://api.infomaniak.com/2/ai/{product_id}/openai/v1",
        defaultModel = "llama3",
        suggestedModels = listOf("llama3", "mixtral"),
        keyHint = "Infomaniak API token",
        urlTemplateNote = "Replace {product_id} with your Infomaniak AI Tools product ID."
    ),

    // --- Multi-provider routers, hubs & enterprise clouds ---
    OPENROUTER(
        label = "OpenRouter",
        tier = AiProviderTier.ROUTERS,
        tagline = "Unified gateway across 300+ models",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "anthropic/claude-sonnet-5.5",
        suggestedModels = listOf(
            "anthropic/claude-opus-5.5",
            "anthropic/claude-sonnet-5.5",
            "anthropic/claude-fable-5.2",
            "openai/gpt-6.2-sol",
            "openai/gpt-6-luna",
            "google/gemini-4-neon",
            "x-ai/grok-4.7",
            "deepseek/deepseek-v4.1-flash",
            "deepseek/deepseek-v4.1-flash-1017"
        ),
        keyHint = "sk-or-v1-..."
    ),
    HUGGINGFACE(
        label = "Hugging Face",
        tier = AiProviderTier.ROUTERS,
        tagline = "Inference Providers unified router",
        defaultBaseUrl = "https://router.huggingface.co/v1",
        defaultModel = "deepseek-ai/DeepSeek-V4.1-Flash",
        suggestedModels = listOf(
            "deepseek-ai/DeepSeek-V4.1-Flash",
            "zai-org/GLM-5.3",
            "Qwen/Qwen3.8-27B",
            "meta-llama/Llama-3.3-70B-Instruct"
        ),
        keyHint = "hf_..."
    ),
    NVIDIA_NIM(
        label = "NVIDIA NIM",
        tier = AiProviderTier.ROUTERS,
        tagline = "NVIDIA API catalog & Nemotron",
        defaultBaseUrl = "https://integrate.api.nvidia.com/v1",
        defaultModel = "nvidia/llama-3.3-nemotron-super-49b-v1.5",
        suggestedModels = listOf(
            "nvidia/llama-3.3-nemotron-super-49b-v1.5",
            "meta/llama-3.3-70b-instruct"
        ),
        keyHint = "nvapi-..."
    ),
    GITHUB_MODELS(
        label = "GitHub Models",
        tier = AiProviderTier.ROUTERS,
        tagline = "Developer inference via GitHub token",
        defaultBaseUrl = "https://models.github.ai/inference",
        defaultModel = "openai/gpt-4o-mini",
        suggestedModels = listOf(
            "openai/gpt-4o",
            "openai/gpt-4o-mini",
            "meta/meta-llama-3.1-70b-instruct",
            "meta/meta-llama-3.1-8b-instruct"
        ),
        keyHint = "github_pat_...",
        urlTemplateNote = "Tap Fetch models to list every model enabled for your GitHub token."
    ),
    VERCEL_AI(
        label = "Vercel AI Gateway",
        tier = AiProviderTier.ROUTERS,
        tagline = "Zero-markup multi-provider routing",
        defaultBaseUrl = "https://ai-gateway.vercel.sh/v1",
        defaultModel = "anthropic/claude-sonnet-5.5",
        suggestedModels = listOf(
            "anthropic/claude-sonnet-5.5",
            "anthropic/claude-opus-5.5",
            "openai/gpt-6.2-sol",
            "google/gemini-4-neon",
            "x-ai/grok-4.7"
        ),
        keyHint = "vck_..."
    ),
    REQUESTY(
        label = "Requesty",
        tier = AiProviderTier.ROUTERS,
        tagline = "Smart fallback & spend-capped router",
        defaultBaseUrl = "https://router.requesty.ai/v1",
        defaultModel = "anthropic/claude-sonnet-5.5",
        suggestedModels = listOf(
            "anthropic/claude-sonnet-5.5",
            "openai/gpt-6.2-sol",
            "google/gemini-4-neon",
            "deepseek/deepseek-v4-pro"
        ),
        keyHint = "rqsty-..."
    ),
    GLAMA(
        label = "Glama",
        tier = AiProviderTier.ROUTERS,
        tagline = "Cached multi-model gateway API",
        defaultBaseUrl = "https://gateway.glama.ai/v1",
        defaultModel = "anthropic/claude-sonnet-5.5",
        suggestedModels = listOf(
            "anthropic/claude-sonnet-5.5",
            "openai/gpt-6.2-sol",
            "google/gemini-4-neon"
        ),
        keyHint = "glama_..."
    ),
    NANOGPT(
        label = "NanoGPT",
        tier = AiProviderTier.ROUTERS,
        tagline = "Pay-per-request frontier & open catalog",
        defaultBaseUrl = "https://nano-gpt.com/api/v1",
        defaultModel = "anthropic/claude-sonnet-5.5",
        suggestedModels = listOf(
            "anthropic/claude-sonnet-5.5",
            "openai/gpt-6.2-sol",
            "google/gemini-4-neon",
            "deepseek/deepseek-v4.1-flash"
        ),
        keyHint = "NanoGPT API key"
    ),
    POE(
        label = "Poe",
        tier = AiProviderTier.ROUTERS,
        tagline = "Multi-model catalog via Poe key",
        defaultBaseUrl = "https://api.poe.com/v1",
        defaultModel = "Claude-Sonnet-5.5",
        suggestedModels = listOf(
            "Claude-Sonnet-5.5",
            "Claude-Opus-5.5",
            "GPT-6.2-Sol",
            "Gemini-4-Neon",
            "Grok-4.7"
        ),
        keyHint = "Poe API key"
    ),
    AZURE_OPENAI(
        label = "Azure OpenAI",
        tier = AiProviderTier.ROUTERS,
        tagline = "Microsoft Foundry v1 deployment API",
        defaultBaseUrl = "https://{resource}.openai.azure.com/openai/v1",
        defaultModel = "gpt-6.2-sol",
        suggestedModels = listOf(
            "gpt-6.2-astra",
            "gpt-6.2-sol",
            "gpt-6.1-terra",
            "gpt-6-luna"
        ),
        keyHint = "Azure api-key",
        protocol = AiWireProtocol.AZURE_OPENAI,
        urlTemplateNote = "Replace {resource} with your Azure OpenAI resource name and set Model ID to your deployment."
    ),
    CLOUDFLARE(
        label = "Cloudflare AI",
        tier = AiProviderTier.ROUTERS,
        tagline = "Workers AI serverless edge models",
        defaultBaseUrl = "https://api.cloudflare.com/client/v4/accounts/{account_id}/ai/v1",
        defaultModel = "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
        suggestedModels = listOf(
            "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
            "@cf/meta/llama-3.1-8b-instruct-fast"
        ),
        keyHint = "Cloudflare API token",
        urlTemplateNote = "Replace {account_id} with your Cloudflare account ID."
    ),
    BYTEPLUS(
        label = "BytePlus ModelArk",
        tier = AiProviderTier.ROUTERS,
        tagline = "Global APAC ModelArk runtime API",
        defaultBaseUrl = "https://ark.ap-southeast.bytepluses.com/api/v3",
        defaultModel = "deepseek-v4-pro",
        suggestedModels = listOf(
            "deepseek-v4-pro",
            "deepseek-flash"
        ),
        keyHint = "ModelArk API key",
        urlTemplateNote = "AP-Southeast endpoint. You may also enter a custom endpoint ID (ep-...) as Model ID."
    ),

    // --- Local, self-hosted & custom ---
    OLLAMA(
        label = "Ollama",
        tier = AiProviderTier.LOCAL,
        tagline = "Local or LAN open-weight runner",
        defaultBaseUrl = "http://127.0.0.1:11434/v1",
        defaultModel = "qwen3:8b",
        suggestedModels = listOf(
            "qwen3:8b",
            "qwen3:14b",
            "gemma3:12b",
            "llama3.3:70b",
            "llama3.1:8b",
            "mistral:7b"
        ),
        keyHint = "Optional (not needed locally)",
        requiresApiKey = false,
        urlTemplateNote = "On a physical phone, swap 127.0.0.1 for your host LAN IP (e.g. 192.168.1.x:11434/v1)."
    ),
    LM_STUDIO(
        label = "LM Studio",
        tier = AiProviderTier.LOCAL,
        tagline = "Desktop local server over OpenAI API",
        defaultBaseUrl = "http://127.0.0.1:1234/v1",
        defaultModel = "local-model",
        suggestedModels = listOf("local-model"),
        keyHint = "Optional (not needed locally)",
        requiresApiKey = false,
        urlTemplateNote = "Enable Serve on Local Network in LM Studio and replace 127.0.0.1 with your computer's IP."
    ),
    LLAMA_CPP(
        label = "llama.cpp",
        tier = AiProviderTier.LOCAL,
        tagline = "Lightweight llama-server endpoint",
        defaultBaseUrl = "http://127.0.0.1:8080/v1",
        defaultModel = "default",
        suggestedModels = listOf("default"),
        keyHint = "Optional (--api-key if enabled)",
        requiresApiKey = false,
        urlTemplateNote = "Point 127.0.0.1 to your llama-server host and port when connecting across LAN."
    ),
    VLLM(
        label = "vLLM",
        tier = AiProviderTier.LOCAL,
        tagline = "Self-hosted GPU serving engine",
        defaultBaseUrl = "http://127.0.0.1:8000/v1",
        defaultModel = "default",
        suggestedModels = listOf("default"),
        keyHint = "Optional (--api-key if enabled)",
        requiresApiKey = false,
        urlTemplateNote = "Tap Fetch models to select the exact model served by your vLLM instance."
    ),
    LITELLM(
        label = "LiteLLM Proxy",
        tier = AiProviderTier.LOCAL,
        tagline = "Self-hosted Bedrock, Vertex & AI proxy",
        defaultBaseUrl = "http://127.0.0.1:4000/v1",
        defaultModel = "gpt-6.2-sol",
        suggestedModels = listOf(
            "gpt-6.2-sol",
            "claude-sonnet-5-5",
            "gemini-4-hydrogen"
        ),
        keyHint = "sk-... (virtual key, optional)",
        requiresApiKey = false,
        urlTemplateNote = "Route Amazon Bedrock, Google Vertex AI, or internal gateways through your LiteLLM host."
    ),
    OPEN_WEBUI(
        label = "Open WebUI",
        tier = AiProviderTier.LOCAL,
        tagline = "Self-hosted workspace API bridge",
        defaultBaseUrl = "http://127.0.0.1:3000/api",
        defaultModel = "llama3.1:8b",
        suggestedModels = listOf("llama3.1:8b"),
        keyHint = "sk-... (Open WebUI API key)",
        requiresApiKey = false,
        urlTemplateNote = "Replace 127.0.0.1 with your Open WebUI server address."
    ),
    CUSTOM(
        label = "Custom",
        tier = AiProviderTier.LOCAL,
        tagline = "Any OpenAI-compatible base URL",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "anthropic/claude-sonnet-5.5",
        suggestedModels = listOf(
            "anthropic/claude-sonnet-5.5",
            "openai/gpt-6.2-sol",
            "google/gemini-4-neon",
            "llama3.1:8b"
        ),
        keyHint = "Bearer token (optional for local)",
        requiresApiKey = false
    );

    val displayHost: String
        get() = defaultBaseUrl.substringAfter("://", defaultBaseUrl).substringBefore('/')

    fun matchesQuery(rawQuery: String): Boolean {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return true
        return label.lowercase().contains(q) ||
            name.lowercase().contains(q) ||
            tier.label.lowercase().contains(q) ||
            tagline.lowercase().contains(q) ||
            defaultBaseUrl.lowercase().contains(q) ||
            suggestedModels.any { it.lowercase().contains(q) }
    }

    companion object {
        val DEFAULT_PINNED: List<AiProvider> = listOf(
            OPENAI,
            ANTHROPIC,
            GEMINI,
            OPENROUTER,
            XAI,
            DEEPSEEK,
            MISTRAL,
            GROQ,
            TOGETHER,
            OLLAMA,
            CUSTOM
        )

        fun quickSwitchList(
            active: AiProvider,
            configs: Map<AiProvider, ProviderConfig>
        ): List<AiProvider> {
            val saved = entries.filter { configs[it]?.hasApiKey == true }
            return buildList {
                add(active)
                for (p in saved) {
                    if (p !in this) add(p)
                }
                for (p in DEFAULT_PINNED) {
                    if (p !in this) add(p)
                }
            }
        }
    }
}

@Serializable
data class ProviderConfig(
    val provider: AiProvider,
    val baseUrl: String = provider.defaultBaseUrl,
    val model: String = provider.defaultModel,
    val hasApiKey: Boolean = false
)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val editorFont: EditorFont = EditorFont.SANS,
    val fontSizeSp: Int = 16,
    val lineSpacing: LineSpacingMode = LineSpacingMode.NORMAL,
    val highlightMode: HighlightMode = HighlightMode.FAMILIES,
    val rhymeSensitivity: RhymeSensitivity = RhymeSensitivity.BALANCED,
    val showSyllables: Boolean = true,
    val showSchemeLetters: Boolean = true,
    val showBeatTicks: Boolean = true,
    val activeProvider: AiProvider = AiProvider.OPENAI,
    val temperature: Float = 0.8f,
    val sendFullSongContext: Boolean = false,
    val artistVoice: String = "Concrete everyday imagery, grounded conversational phrasing, internal slant rhymes over predictable pairs. Never sound melodramatic or ornate.",
    val enforceClicheFilter: Boolean = true,
    val bannedCliches: List<String> = DEFAULT_BANNED_CLICHES
) {
    companion object {
        val DEFAULT_BANNED_CLICHES = listOf(
            "neon",
            "shadows",
            "echoes",
            "static",
            "electric",
            "tapestry",
            "embers",
            "abyss",
            "kaleidoscope",
            "whisper",
            "breaking chains",
            "ignite",
            "shatter",
            "symphony",
            "horizon",
            "fire and desire"
        )
    }
}
