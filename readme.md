## Общая информация.

В этом репозитории собраны все лабораторные работы за первую часть курса "Визуальное программирование", а также работа по клиент - серверному взаимодействию по протоколу ZMQ (передача телеметрии и данных о местоположении).

Ознакомиться с подробной информацией о каждой из лабораторных работ за первую часть курса можно перейдя на любую из веток, соответствующих по имени (напр. androidCalculatorLab или media_player_&_gps).

Далее в этом README будет указана информация только о работе над второй частью курса.

## ZMQ. Передача данных телеметрии на сервер.

За основу взята лабораторная прошлого семестра (socketsActivity), где происходила лишь передача hello и OK между клиентом в виде Android и сервером в виде ПК.

### Реализована передача данных о местоположении и временная метка.

По опыту из предыдущего семестра:

```kotlin

        json.put("Latitude", location?.latitude ?: 0.0)
        json.put("Longitude", location?.longitude ?: 0.0)
        json.put("Altitude", location?.altitude ?: 0.0)
        json.put("Accuracy", location?.accuracy ?: 0.0)
        json.put("CurrentTime", System.currentTimeMillis())

```

### Реализована передача данных о телеметрии.

Параметры CellIdentity, EARFCN, MCC, MNC, PCI, TAC, ASU_level, CQI, RSRP, RSRQ, RSSI, RSSNR, Timing_Advance:

```kotlin

                cellJson.put("CellIdentity", id.ci)
                cellJson.put("EARFCN", id.earfcn)
                cellJson.put("MCC", id.mccString)
                cellJson.put("MNC", id.mncString)
                cellJson.put("PCI", id.pci)
                cellJson.put("TAC", id.tac)

                cellJson.put("ASU_Level", sig.asuLevel)
                cellJson.put("CQI", sig.cqi)
                cellJson.put("RSRP", sig.rsrp)
                cellJson.put("RSRQ", sig.rsrq)
                cellJson.put("RSSI", sig.rssi)
                cellJson.put("RSSNR", sig.rssnr)
                cellJson.put("Timing_Advance", sig.timingAdvance)

```

И других. (в зависимости от того, получаем мы данные от Lte, или от Gsm.)

### TODO

В скором времени планируется реализация постоянного (фонового) отправления данных с телефона на сервер. На данный момент отправление данных происходит именно по нажатию кнопки на интерфейсе. В смежном репозитории (visuals-zmq-map) находится серверная часть.