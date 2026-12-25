package com.example.data

object EngineeringPresets {

    fun all(): List<MechProjectModel> = listOf(
        createV8Engine(),
        createNuclearPlant(),
        createFourWheelRover(),
        createGasTurbine(),
        createAutomatedFactory(),
        createSpaceStation(),
        createElectricGenerator(),
        createHydroPumpRig(),
        createGearboxTransmission(),
        createRoboticActuator(),
    )

    fun byId(id: String): MechProjectModel = all().firstOrNull { it.id == id } ?: createV8Engine()

    fun createV8Engine(): MechProjectModel {
        val parts = mutableListOf(
            MechPart("blk", "Блок цилиндров V8", PartShape.BOX, "cast_iron", 0f, 0.55f, 0f, sx = 2.6f, sy = 0.85f, sz = 1.5f, isStatic = true),
            MechPart("crank", "Коленчатый вал", PartShape.SHAFT, "steel_45", 0f, 0.25f, 0f, rx = 0f, ry = 90f, sx = 3.1f, sy = 0.34f, sz = 0.34f, targetRpm = 3400f),
            MechPart("fly", "Маховик", PartShape.GEAR, "titanium_ti64", 1.75f, 0.25f, 0f, ry = 90f, sx = 0.95f, sy = 0.95f, sz = 0.24f, targetRpm = 3400f),
            MechPart("pul", "Шкив ГРМ", PartShape.GEAR, "aluminum_6061", -1.65f, 0.25f, 0f, ry = 90f, sx = 0.65f, sy = 0.65f, sz = 0.20f, targetRpm = 1700f),
            MechPart("rad", "Радиатор охл.", PartShape.RADIATOR, "copper_cu", -2.15f, 0.95f, 0f, sx = 0.28f, sy = 1.2f, sz = 1.45f, isStatic = true, powerMw = -0.05f),
            MechPart("alt", "Генератор 24В", PartShape.GENERATOR, "copper_cu", -1.45f, 1.05f, 0.85f, sx = 0.55f, sy = 0.55f, sz = 0.65f, targetRpm = 3400f, powerMw = 0.18f),
            MechPart("turb", "Турбокомпрессор", PartShape.TURBINE, "titanium_ti64", 1.35f, 1.35f, 0.55f, sx = 0.65f, sy = 0.65f, sz = 0.65f, targetRpm = 18000f, pressureBar = 2.4f),
            MechPart("sens", "Датчик детонации", PartShape.SENSOR, "plasma_quartz", 0f, 1.45f, -0.7f, sx = 0.35f, sy = 0.35f, sz = 0.35f),
        )
        val xs = listOf(-0.9f, -0.3f, 0.3f, 0.9f)
        val conns = mutableListOf(
            MechConnection("c_crk_fly", "crank", "fly", ConnectionType.SHAFT),
            MechConnection("c_crk_pul", "crank", "pul", ConnectionType.SHAFT),
            MechConnection("c_crk_alt", "crank", "alt", ConnectionType.SHAFT),
            MechConnection("c_blk_rad", "blk", "rad", ConnectionType.PIPE),
            MechConnection("c_blk_trb", "blk", "turb", ConnectionType.PIPE),
            MechConnection("c_alt_sns", "alt", "sens", ConnectionType.WIRE),
            MechConnection("c_sns_rad", "sens", "rad", ConnectionType.SENSOR_LINK),
        )
        xs.forEachIndexed { i, x ->
            val pL = "p_l_$i"
            val pR = "p_r_$i"
            parts += MechPart(pL, "Поршень L${i + 1}", PartShape.PISTON, "aluminum_6061", x, 1.15f, -0.46f, rx = -28f, sx = 0.38f, sy = 0.62f, sz = 0.38f, targetRpm = 3400f, maxTempC = 920f)
            parts += MechPart(pR, "Поршень R${i + 1}", PartShape.PISTON, "aluminum_6061", x, 1.15f, 0.46f, rx = 28f, sx = 0.38f, sy = 0.62f, sz = 0.38f, targetRpm = 3400f, maxTempC = 920f)
            conns += MechConnection("cw_l_$i", "crank", pL, ConnectionType.SHAFT)
            conns += MechConnection("cw_r_$i", "crank", pR, ConnectionType.SHAFT)
        }
        return MechProjectModel("preset_v8", "ДВС V8 Twin-Turbo", ProjectCategory.ENGINE, "8-цилиндровый V-образный двигатель с турбиной и охлаждением.", parts, conns, true)
    }

    fun createNuclearPlant(): MechProjectModel {
        val parts = listOf(
            MechPart("base", "Плита фундамента", PartShape.PLATE, "sic_ceramic", 0f, 0.08f, 0f, sx = 5.2f, sy = 0.25f, sz = 4.0f, isStatic = true),
            MechPart("core", "Активная зона (абстр.)", PartShape.REACTOR_CORE, "plasma_quartz", -1.4f, 1.15f, 0f, sx = 1.25f, sy = 1.75f, sz = 1.25f, isStatic = true, powerMw = 850f, maxTempC = 780f, pressureBar = 72f),
            MechPart("shield", "Защитная оболочка", PartShape.HEX_PRISM, "tungsten", -1.4f, 1.15f, 0f, sx = 1.68f, sy = 1.95f, sz = 1.68f, isStatic = true),
            MechPart("pump1", "Цирк. насос", PartShape.PUMP, "stainless_316", -0.15f, 0.58f, 0.85f, sx = 0.72f, sy = 0.68f, sz = 0.72f, targetRpm = 1800f, pressureBar = 68f, powerMw = -18f),
            MechPart("turb1", "Паровая турбина", PartShape.TURBINE, "titanium_ti64", 0.35f, 1.15f, -0.45f, sx = 1.2f, sy = 0.9f, sz = 0.9f, targetRpm = 3000f, pressureBar = 42f),
            MechPart("gen1", "Турбогенератор", PartShape.GENERATOR, "copper_cu", 1.55f, 1.05f, -0.45f, sx = 1.05f, sy = 0.9f, sz = 0.9f, targetRpm = 3000f, powerMw = 620f),
            MechPart("trf", "Трансформатор", PartShape.TRANSFORMER, "copper_cu", 2.2f, 0.72f, 1.0f, sx = 0.8f, sy = 0.85f, sz = 0.8f, isStatic = true, powerMw = -10f),
            MechPart("cool1", "Градирня №1", PartShape.COOLING_TOWER, "corundum", -1.25f, 1.55f, -1.5f, sx = 1.25f, sy = 2.6f, sz = 1.25f, isStatic = true, powerMw = -12f),
            MechPart("cool2", "Градирня №2", PartShape.COOLING_TOWER, "corundum", 0.65f, 1.55f, -1.5f, sx = 1.25f, sy = 2.6f, sz = 1.25f, isStatic = true, powerMw = -12f),
            MechPart("sens_r", "Сенсор потока", PartShape.SENSOR, "antigrav_alloy", -1.4f, 2.38f, 0f, sx = 0.4f, sy = 0.4f, sz = 0.4f),
            MechPart("bat", "Резерв АКБ", PartShape.BATTERY, "graphene_aero", 1.2f, 0.55f, 1.25f, sx = 0.9f, sy = 0.62f, sz = 0.7f, powerMw = -5f),
        )
        val conns = listOf(
            MechConnection("n1", "core", "pump1", ConnectionType.PIPE),
            MechConnection("n2", "pump1", "turb1", ConnectionType.PIPE),
            MechConnection("n3", "turb1", "gen1", ConnectionType.SHAFT),
            MechConnection("n4", "gen1", "trf", ConnectionType.WIRE),
            MechConnection("n5", "gen1", "bat", ConnectionType.WIRE),
            MechConnection("n6", "core", "cool1", ConnectionType.PIPE),
            MechConnection("n7", "turb1", "cool2", ConnectionType.PIPE),
            MechConnection("n8", "sens_r", "pump1", ConnectionType.SENSOR_LINK),
            MechConnection("n9", "sens_r", "cool1", ConnectionType.SENSOR_LINK),
        )
        return MechProjectModel("preset_npp", "АЭС «Орион-4»", ProjectCategory.POWER_PLANT, "Безопасная абстрактная модель энергоблока с охлаждением и сетью.", parts, conns, true)
    }

    fun createFourWheelRover(): MechProjectModel {
        val parts = listOf(
            MechPart("ch", "Шасси 4WD", PartShape.FRAME, "carbon_fiber", 0f, 0.72f, 0f, sx = 2.2f, sy = 0.35f, sz = 1.3f),
            MechPart("deck", "Корпус ровера", PartShape.ARMOR_PLATE, "titanium_ti64", 0f, 1.05f, 0f, sx = 1.8f, sy = 0.45f, sz = 1.15f),
            MechPart("w1", "Колесо FL", PartShape.WHEEL, "neoprene", -0.95f, 0.45f, -0.88f, rx = 90f, sx = 0.85f, sy = 0.85f, sz = 0.35f, targetRpm = 420f),
            MechPart("w2", "Колесо FR", PartShape.WHEEL, "neoprene", -0.95f, 0.45f, 0.88f, rx = 90f, sx = 0.85f, sy = 0.85f, sz = 0.35f, targetRpm = 420f),
            MechPart("w3", "Колесо RL", PartShape.WHEEL, "neoprene", 0.95f, 0.45f, -0.88f, rx = 90f, sx = 0.85f, sy = 0.85f, sz = 0.35f, targetRpm = 420f),
            MechPart("w4", "Колесо RR", PartShape.WHEEL, "neoprene", 0.95f, 0.45f, 0.88f, rx = 90f, sx = 0.85f, sy = 0.85f, sz = 0.35f, targetRpm = 420f),
            MechPart("bat", "АКБ 400 кВт·ч", PartShape.BATTERY, "graphene_aero", 0f, 1.38f, 0f, sx = 1.1f, sy = 0.3f, sz = 0.8f, powerMw = 0.4f),
            MechPart("arm", "Манипулятор", PartShape.ROBOT_ARM, "aluminum_6061", -0.8f, 1.7f, 0f, sx = 0.55f, sy = 1.1f, sz = 0.35f, targetRpm = 45f, powerMw = -0.04f),
            MechPart("ant", "Лидар и антенна", PartShape.ANTENNA, "plasma_quartz", 0.65f, 1.85f, 0f, sx = 0.35f, sy = 0.9f, sz = 0.35f),
            MechPart("sol", "Солн. крыло", PartShape.SOLAR_PANEL, "quartz_fused", 0.65f, 1.48f, -0.85f, sx = 0.95f, sy = 0.12f, sz = 0.7f, powerMw = 0.08f),
        )
        val conns = listOf(
            MechConnection("r1", "bat", "w1", ConnectionType.WIRE),
            MechConnection("r2", "bat", "w2", ConnectionType.WIRE),
            MechConnection("r3", "bat", "w3", ConnectionType.WIRE),
            MechConnection("r4", "bat", "w4", ConnectionType.WIRE),
            MechConnection("r5", "bat", "arm", ConnectionType.WIRE),
            MechConnection("r6", "sol", "bat", ConnectionType.WIRE),
            MechConnection("r7", "ant", "arm", ConnectionType.SENSOR_LINK),
        )
        return MechProjectModel("preset_rover", "4WD Робот-разведчик", ProjectCategory.ROBOT, "Автономный четырёхколёсный робот с манипулятором и солнечной панелью.", parts, conns, true)
    }

    fun createGasTurbine(): MechProjectModel {
        val parts = listOf(
            MechPart("inlet", "Воздухозаборник", PartShape.CONE, "aluminum_6061", -1.9f, 1.0f, 0f, rz = -90f, sx = 1.2f, sy = 1.2f, sz = 1.2f),
            MechPart("comp", "Компрессор", PartShape.TURBINE, "titanium_ti64", -1.0f, 1.0f, 0f, sx = 1.25f, sy = 1.25f, sz = 1.25f, targetRpm = 14000f, pressureBar = 18f),
            MechPart("comb", "Камера сгорания", PartShape.CYLINDER, "sic_ceramic", 0.1f, 1.0f, 0f, rz = 90f, sx = 1.15f, sy = 1.4f, sz = 1.15f, maxTempC = 1650f, pressureBar = 22f, powerMw = 85f),
            MechPart("t_st", "Турбина выс. давл.", PartShape.TURBINE, "neutronium_0", 1.15f, 1.0f, 0f, sx = 1.2f, sy = 1.2f, sz = 1.2f, targetRpm = 14000f, maxTempC = 1400f),
            MechPart("noz", "Сопло реактивное", PartShape.NOZZLE, "tungsten", 2.05f, 1.0f, 0f, rz = 90f, sx = 0.95f, sy = 1.1f, sz = 0.95f),
            MechPart("sh", "Главный вал", PartShape.SHAFT, "steel_45", 0f, 1.0f, 0f, rx = 0f, ry = 0f, rz = 90f, sx = 0.25f, sy = 3.2f, sz = 0.25f, targetRpm = 14000f),
            MechPart("base1", "Опора передняя", PartShape.FRAME, "steel_45", -1.0f, 0.3f, 0f, sx = 0.5f, sy = 0.65f, sz = 1.15f, isStatic = true),
            MechPart("base2", "Опора задняя", PartShape.FRAME, "steel_45", 1.1f, 0.3f, 0f, sx = 0.5f, sy = 0.65f, sz = 1.15f, isStatic = true),
        )
        val conns = listOf(
            MechConnection("t1", "inlet", "comp", ConnectionType.PIPE),
            MechConnection("t2", "comp", "comb", ConnectionType.PIPE),
            MechConnection("t3", "comb", "t_st", ConnectionType.PIPE),
            MechConnection("t4", "t_st", "noz", ConnectionType.PIPE),
            MechConnection("t5", "comp", "sh", ConnectionType.SHAFT),
            MechConnection("t6", "sh", "t_st", ConnectionType.SHAFT),
        )
        return MechProjectModel("preset_turbine", "Газовая турбина JT-9", ProjectCategory.ENGINE, "Многоступенчатый ТРД с керамической камерой сгорания.", parts, conns, true)
    }

    fun createAutomatedFactory(): MechProjectModel {
        val parts = listOf(
            MechPart("fl", "Цех — фундамент", PartShape.PLATE, "cast_iron", 0f, 0.08f, 0f, sx = 5.4f, sy = 0.22f, sz = 3.6f, isStatic = true),
            MechPart("conv1", "Конвейер A", PartShape.CONVEYOR, "steel_45", -1.2f, 0.42f, 0f, sx = 2.1f, sy = 0.36f, sz = 0.72f, targetRpm = 60f, powerMw = -0.15f),
            MechPart("conv2", "Конвейер B", PartShape.CONVEYOR, "steel_45", 1.2f, 0.42f, 0f, sx = 2.1f, sy = 0.36f, sz = 0.72f, targetRpm = 60f, powerMw = -0.15f),
            MechPart("arm1", "Робот-сварщик 1", PartShape.ROBOT_ARM, "amber_x".let { "titanium_ti64" }, -0.8f, 1.15f, -0.95f, sx = 0.55f, sy = 1.45f, sz = 0.55f, targetRpm = 40f, powerMw = -0.4f),
            MechPart("arm2", "Робот-сборщик 2", PartShape.ROBOT_ARM, "copper_cu", 0.9f, 1.15f, 0.95f, sx = 0.55f, sy = 1.45f, sz = 0.55f, targetRpm = 52f, powerMw = -0.45f),
            MechPart("tr", "Подстанция", PartShape.TRANSFORMER, "copper_cu", -2.1f, 0.9f, 1.15f, sx = 0.9f, sy = 1.15f, sz = 0.9f, isStatic = true, powerMw = 3.2f),
            MechPart("bat", "Буфер энергии", PartShape.BATTERY, "graphene_aero", -0.8f, 0.72f, 1.2f, sx = 0.95f, sy = 0.7f, sz = 0.65f, powerMw = 0.8f),
            MechPart("sens1", "Опт. датчик", PartShape.SENSOR, "plasma_quartz", 0f, 1.05f, 0f, sx = 0.36f, sy = 0.36f, sz = 0.36f),
            MechPart("cool", "Чиллер", PartShape.RADIATOR, "aluminum_6061", 2.1f, 0.95f, -1.05f, sx = 0.65f, sy = 1.2f, sz = 0.85f, isStatic = true, powerMw = -0.25f),
        )
        val conns = listOf(
            MechConnection("f1", "tr", "bat", ConnectionType.WIRE),
            MechConnection("f2", "tr", "arm1", ConnectionType.WIRE),
            MechConnection("f3", "tr", "arm2", ConnectionType.WIRE),
            MechConnection("f4", "bat", "conv1", ConnectionType.WIRE),
            MechConnection("f5", "bat", "conv2", ConnectionType.WIRE),
            MechConnection("f6", "sens1", "arm1", ConnectionType.SENSOR_LINK),
            MechConnection("f7", "sens1", "arm2", ConnectionType.SENSOR_LINK),
            MechConnection("f8", "cool", "arm1", ConnectionType.PIPE),
        )
        return MechProjectModel("preset_factory", "Роботизированный завод", ProjectCategory.FACTORY, "Автоматизированная линия с двумя манипуляторами, датчиками и охлаждением.", parts, conns, true)
    }

    fun createSpaceStation(): MechProjectModel {
        val parts = listOf(
            MechPart("hub", "Центральный узел", PartShape.HAB_MODULE, "titanium_ti64", 0f, 1.2f, 0f, sx = 1.4f, sy = 1.2f, sz = 1.4f),
            MechPart("dock", "Шлюзовой модуль", PartShape.CYLINDER, "stainless_316", 0f, 1.2f, 1.45f, rx = 90f, sx = 0.8f, sy = 1.4f, sz = 0.8f),
            MechPart("lab", "Научный отсек", PartShape.HAB_MODULE, "aluminum_6061", 0f, 1.2f, -1.55f, sx = 1.0f, sy = 0.95f, sz = 1.6f),
            MechPart("s_l", "Солн. ферма L", PartShape.SOLAR_PANEL, "quartz_fused", -2.2f, 1.2f, 0f, sx = 2.6f, sy = 0.14f, sz = 1.15f, powerMw = 4.5f),
            MechPart("s_r", "Солн. ферма R", PartShape.SOLAR_PANEL, "quartz_fused", 2.2f, 1.2f, 0f, sx = 2.6f, sy = 0.14f, sz = 1.15f, powerMw = 4.5f),
            MechPart("ring", "Гиро-ротор", PartShape.GEAR, "antigrav_alloy", 0f, 1.2f, 0f, sx = 2.35f, sy = 2.35f, sz = 0.25f, targetRpm = 12f),
            MechPart("ant", "Связь дальняя", PartShape.ANTENNA, "vibranium_x", 0f, 2.25f, -0.2f, sx = 0.45f, sy = 1.15f, sz = 0.45f),
            MechPart("rad", "ИК-радиатор", PartShape.RADIATOR, "graphene_aero", 0f, 0.25f, -1.2f, sx = 1.2f, sy = 0.7f, sz = 0.2f),
        )
        val conns = listOf(
            MechConnection("sp1", "s_l", "hub", ConnectionType.WIRE),
            MechConnection("sp2", "s_r", "hub", ConnectionType.WIRE),
            MechConnection("sp3", "hub", "lab", ConnectionType.PIPE),
            MechConnection("sp4", "hub", "dock", ConnectionType.WELD),
            MechConnection("sp5", "hub", "ant", ConnectionType.SENSOR_LINK),
            MechConnection("sp6", "lab", "rad", ConnectionType.PIPE),
        )
        return MechProjectModel("preset_space", "Станция «Авангард»", ProjectCategory.SPACE_STATION, "Орбитальный модуль с солнечными фермами, гирокольцом и радиаторами.", parts, conns, true)
    }

    fun createElectricGenerator(): MechProjectModel = MechProjectModel(
        "preset_emotor",
        "Электропривод E-900",
        ProjectCategory.ENGINE,
        "Синхронный электродвигатель с медным статором и ротором.",
        parts = listOf(
            MechPart("st", "Статор медный", PartShape.CYLINDER, "copper_cu", 0f, 0.9f, 0f, rz = 90f, sx = 1.4f, sy = 1.6f, sz = 1.4f, isStatic = true, powerMw = 0.9f),
            MechPart("rt", "Ротор", PartShape.ROTOR, "steel_45", 0f, 0.9f, 0f, sx = 1.0f, sy = 1.0f, sz = 1.8f, targetRpm = 6000f),
            MechPart("sh", "Вал", PartShape.SHAFT, "titanium_ti64", 1.35f, 0.9f, 0f, rz = 90f, sx = 0.3f, sy = 1.4f, sz = 0.3f, targetRpm = 6000f),
            MechPart("inv", "Инвертор", PartShape.CAPACITOR, "plasma_quartz", -1.2f, 0.85f, 0.95f, sx = 0.7f, sy = 0.85f, sz = 0.55f, isStatic = true, powerMw = -0.1f),
        ),
        connections = listOf(
            MechConnection("em1", "inv", "st", ConnectionType.WIRE),
            MechConnection("em2", "rt", "sh", ConnectionType.SHAFT),
        ),
        isBuiltIn = true,
    )

    fun createHydroPumpRig(): MechProjectModel = MechProjectModel(
        "preset_pump",
        "Гидронасос HP-40",
        ProjectCategory.ENGINE,
        "Центробежный насос высокого давления.",
        parts = listOf(
            MechPart("pm", "Корпус насоса", PartShape.PUMP, "stainless_316", 0f, 0.8f, 0f, sx = 1.4f, sy = 1.1f, sz = 1.2f, targetRpm = 2400f, pressureBar = 38f),
            MechPart("p_in", "Впускная труба", PartShape.PIPE, "aluminum_6061", -1.2f, 0.8f, 0f, rz = 90f, sx = 0.5f, sy = 1.4f, sz = 0.5f, isStatic = true),
            MechPart("p_out", "Напорная линия", PartShape.PIPE, "copper_cu", 1.2f, 1.25f, 0f, sx = 0.5f, sy = 1.6f, sz = 0.5f, isStatic = true),
            MechPart("vlv", "Клапан", PartShape.VALVE, "bronze", 1.2f, 2.0f, 0f, sx = 0.65f, sy = 0.55f, sz = 0.65f, isStatic = true),
        ),
        connections = listOf(
            MechConnection("hp1", "p_in", "pm", ConnectionType.PIPE),
            MechConnection("hp2", "pm", "p_out", ConnectionType.PIPE),
            MechConnection("hp3", "p_out", "vlv", ConnectionType.PIPE),
        ),
        isBuiltIn = true,
    )

    fun createGearboxTransmission(): MechProjectModel = MechProjectModel(
        "preset_gearbox",
        "Редуктор 3.8:1",
        ProjectCategory.ENGINE,
        "Двухступенчатая шестерёнчатая передача.",
        parts = listOf(
            MechPart("g1", "Ведущая шестерня", PartShape.GEAR, "steel_45", -0.95f, 0.9f, 0f, sx = 0.9f, sy = 0.9f, sz = 0.38f, targetRpm = 3000f),
            MechPart("g2", "Промежуточная", PartShape.GEAR, "titanium_ti64", 0.0f, 0.9f, 0f, sx = 1.35f, sy = 1.35f, sz = 0.38f, targetRpm = -1500f),
            MechPart("g3", "Ведомая шестерня", PartShape.GEAR, "bronze", 1.15f, 0.9f, 0f, sx = 1.65f, sy = 1.65f, sz = 0.42f, targetRpm = 780f),
            MechPart("fr", "Картер", PartShape.FRAME, "cast_iron", 0.1f, 0.25f, 0f, sx = 3.5f, sy = 0.35f, sz = 1.1f, isStatic = true),
        ),
        connections = listOf(
            MechConnection("gb1", "g1", "g2", ConnectionType.SHAFT),
            MechConnection("gb2", "g2", "g3", ConnectionType.SHAFT),
        ),
        isBuiltIn = true,
    )

    fun createRoboticActuator(): MechProjectModel = MechProjectModel(
        "preset_actuator",
        "Сервопривод S-Arc",
        ProjectCategory.ROBOT,
        "Артикулированный роботизированный привод с обратной связью.",
        parts = listOf(
            MechPart("bs", "База", PartShape.HEX_PRISM, "cast_iron", 0f, 0.25f, 0f, sx = 1.1f, sy = 0.45f, sz = 1.1f, isStatic = true),
            MechPart("srv1", "Серво J1", PartShape.SERVO, "titanium_ti64", 0f, 0.78f, 0f, sx = 0.72f, sy = 0.72f, sz = 0.72f, targetRpm = 90f),
            MechPart("arm1", "Плечо", PartShape.FRAME, "carbon_fiber", 0.4f, 1.45f, 0f, rz = -22f, sx = 0.35f, sy = 1.35f, sz = 0.35f),
            MechPart("srv2", "Серво J2", PartShape.SERVO, "aluminum_6061", 0.78f, 2.0f, 0f, sx = 0.52f, sy = 0.52f, sz = 0.52f, targetRpm = -120f),
            MechPart("grip", "Захват", PartShape.ROBOT_ARM, "copper_cu", 1.35f, 1.85f, 0f, rz = -55f, sx = 0.35f, sy = 0.85f, sz = 0.35f),
            MechPart("sn", "Энкодер", PartShape.SENSOR, "plasma_quartz", 0f, 0.9f, 0.55f, sx = 0.28f, sy = 0.28f, sz = 0.28f),
        ),
        connections = listOf(
            MechConnection("ac1", "bs", "srv1", ConnectionType.WELD),
            MechConnection("ac2", "srv1", "arm1", ConnectionType.HINGE),
            MechConnection("ac3", "arm1", "srv2", ConnectionType.HINGE),
            MechConnection("ac4", "srv2", "grip", ConnectionType.HINGE),
            MechConnection("ac5", "sn", "srv1", ConnectionType.SENSOR_LINK),
        ),
        isBuiltIn = true,
    )
}
