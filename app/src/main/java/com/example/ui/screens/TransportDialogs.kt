package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BusRoute
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.ui.theme.CrimsonAbsent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusRouteEditorDialog(
    initialRoute: BusRoute?,
    staffProfiles: List<StaffProfile>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (BusRoute) -> Unit
) {
    var routeNo by remember(initialRoute) { mutableStateOf(initialRoute?.routeNo.orEmpty()) }
    var routeName by remember(initialRoute) { mutableStateOf(initialRoute?.routeName.orEmpty()) }
    var busNumber by remember(initialRoute) { mutableStateOf(initialRoute?.busNumber.orEmpty()) }
    var stops by remember(initialRoute) { mutableStateOf(initialRoute?.stops.orEmpty()) }

    val staffByUid = remember(staffProfiles) {
        staffProfiles.associateBy { it.userId.ifBlank { it.id } }
    }
    val staffByUniqueId = remember(staffProfiles) {
        staffProfiles.associateBy { it.resolvedUniqueId.uppercase() }
    }

    var driverName by remember(initialRoute) { mutableStateOf(initialRoute?.driverName.orEmpty()) }
    var driverMobile by remember(initialRoute) { mutableStateOf(initialRoute?.driverMobile.orEmpty()) }
    var driverUid by remember(initialRoute) { mutableStateOf(initialRoute?.driverUid.orEmpty()) }
    var driverStaffId by remember(initialRoute, staffByUid) {
        mutableStateOf(
            initialRoute?.driverStaffId?.ifBlank { null }
                ?: staffByUid[initialRoute?.driverUid]?.resolvedUniqueId.orEmpty()
        )
    }

    var conductorName by remember(initialRoute) { mutableStateOf(initialRoute?.conductorName.orEmpty()) }
    var conductorMobile by remember(initialRoute) { mutableStateOf(initialRoute?.conductorMobile.orEmpty()) }
    var conductorUid by remember(initialRoute) { mutableStateOf(initialRoute?.conductorUid.orEmpty()) }
    var conductorStaffId by remember(initialRoute, staffByUid) {
        mutableStateOf(
            initialRoute?.conductorStaffId?.ifBlank { null }
                ?: staffByUid[initialRoute?.conductorUid]?.resolvedUniqueId.orEmpty()
        )
    }

    var inchargeName by remember(initialRoute) { mutableStateOf(initialRoute?.inchargeTeacherName.orEmpty()) }
    var inchargeMobile by remember(initialRoute) { mutableStateOf(initialRoute?.inchargeTeacherMobile.orEmpty()) }
    var inchargeUid by remember(initialRoute) { mutableStateOf(initialRoute?.inchargeTeacherUid.orEmpty()) }
    var inchargeStaffId by remember(initialRoute, staffByUid) {
        mutableStateOf(
            initialRoute?.inchargeTeacherStaffId?.ifBlank { null }
                ?: staffByUid[initialRoute?.inchargeTeacherUid]?.resolvedUniqueId.orEmpty()
        )
    }

    var incharge2Name by remember(initialRoute) { mutableStateOf(initialRoute?.inchargeTeacher2Name.orEmpty()) }
    var incharge2Mobile by remember(initialRoute) { mutableStateOf(initialRoute?.inchargeTeacher2Mobile.orEmpty()) }
    var incharge2Uid by remember(initialRoute) { mutableStateOf(initialRoute?.inchargeTeacher2Uid.orEmpty()) }
    var incharge2StaffId by remember(initialRoute, staffByUid) {
        mutableStateOf(
            initialRoute?.inchargeTeacher2StaffId?.ifBlank { null }
                ?: staffByUid[initialRoute?.inchargeTeacher2Uid]?.resolvedUniqueId.orEmpty()
        )
    }

    var active by remember(initialRoute) { mutableStateOf(initialRoute?.active ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val driverCandidates = remember(staffProfiles) {
        staffProfiles.filter {
            val r = StaffRole.safeValueOf(it.role)
            r == StaffRole.BUS_STAFF || r == StaffRole.DRIVER || r == StaffRole.CONDUCTOR || r == StaffRole.STAFF
        }.ifEmpty { staffProfiles }
    }
    val teacherCandidates = remember(staffProfiles) {
        staffProfiles.filter {
            val r = StaffRole.safeValueOf(it.role)
            r == StaffRole.BUS_STAFF || r == StaffRole.BUS_INCHARGE || r == StaffRole.TEACHER || r == StaffRole.PRINCIPAL || r == StaffRole.ADMIN
        }.ifEmpty { staffProfiles }
    }

    val canSubmit = routeNo.trim().isNotBlank() &&
        routeName.trim().isNotBlank() &&
        busNumber.trim().isNotBlank() &&
        !isBusy

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.DirectionsBus,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (initialRoute == null) "नया बस रूट जोड़ें (Add Bus Route)" else "बस रूट अपडेट करें (Edit Bus Route)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = routeNo,
                        onValueChange = { routeNo = it },
                        label = { Text("रूट क्र.*") },
                        placeholder = { Text("Route-01") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bus_route_no_input")
                    )
                    OutlinedTextField(
                        value = busNumber,
                        onValueChange = { busNumber = it },
                        label = { Text("बस नंबर*") },
                        placeholder = { Text("MP-42-P-1024") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("bus_number_input")
                    )
                }

                OutlinedTextField(
                    value = routeName,
                    onValueChange = { routeName = it },
                    label = { Text("रूट का नाम (Route Name)*") },
                    placeholder = { Text("शाजापुर - मक्सी - दुपाड़ा रोड") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bus_route_name_input")
                )

                OutlinedTextField(
                    value = stops,
                    onValueChange = { stops = it },
                    label = { Text("मुख्य स्टॉपेज (Bus Stops)") },
                    placeholder = { Text("एबी रोड, टंकी चौराहा, लालघाटी, मक्सी") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                // Driver Section
                Text(
                    text = "चालक विवरण (Driver Details)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (driverCandidates.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        driverCandidates.take(8).forEach { staff ->
                            val uid = staff.userId.ifBlank { staff.id }
                            val uniq = staff.resolvedUniqueId
                            FilterChip(
                                selected = (driverUid == uid && uid.isNotBlank()) ||
                                    (driverStaffId.equals(uniq, ignoreCase = true) && uniq.isNotBlank()),
                                onClick = {
                                    driverUid = uid
                                    driverStaffId = uniq
                                    driverName = staff.displayName
                                    if (staff.mobileNumber.isNotBlank()) driverMobile = staff.mobileNumber
                                },
                                label = { Text("${staff.displayName.take(14)} ($uniq)") }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = driverName,
                        onValueChange = { driverName = it },
                        label = { Text("चालक नाम") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = driverMobile,
                        onValueChange = { driverMobile = it },
                        label = { Text("मोबाइल नं.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = driverStaffId,
                    onValueChange = { typed ->
                        driverStaffId = typed.uppercase()
                        val matched = staffByUniqueId[typed.trim().uppercase()]
                        if (matched != null) {
                            driverUid = matched.userId.ifBlank { matched.id }
                            if (matched.displayName.isNotBlank()) driverName = matched.displayName
                            if (matched.mobileNumber.isNotBlank()) driverMobile = matched.mobileNumber
                        }
                    },
                    label = { Text("चालक यूनिक आईडी (Driver ID — जैसे DRV-1042)") },
                    supportingText = {
                        val matched = staffByUniqueId[driverStaffId.trim().uppercase()]
                        if (matched != null) {
                            Text("✓ लिंक किया गया: ${matched.displayName}", color = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("driver_unique_id_input")
                )

                HorizontalDivider()

                // Conductor Section
                Text(
                    text = "कंडक्टर विवरण (Conductor Details)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (driverCandidates.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        driverCandidates.take(8).forEach { staff ->
                            val uid = staff.userId.ifBlank { staff.id }
                            val uniq = staff.resolvedUniqueId
                            FilterChip(
                                selected = (conductorUid == uid && uid.isNotBlank()) ||
                                    (conductorStaffId.equals(uniq, ignoreCase = true) && uniq.isNotBlank()),
                                onClick = {
                                    conductorUid = uid
                                    conductorStaffId = uniq
                                    conductorName = staff.displayName
                                    if (staff.mobileNumber.isNotBlank()) conductorMobile = staff.mobileNumber
                                },
                                label = { Text("${staff.displayName.take(14)} ($uniq)") }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = conductorName,
                        onValueChange = { conductorName = it },
                        label = { Text("कंडक्टर नाम") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = conductorMobile,
                        onValueChange = { conductorMobile = it },
                        label = { Text("मोबाइल नं.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = conductorStaffId,
                    onValueChange = { typed ->
                        conductorStaffId = typed.uppercase()
                        val matched = staffByUniqueId[typed.trim().uppercase()]
                        if (matched != null) {
                            conductorUid = matched.userId.ifBlank { matched.id }
                            if (matched.displayName.isNotBlank()) conductorName = matched.displayName
                            if (matched.mobileNumber.isNotBlank()) conductorMobile = matched.mobileNumber
                        }
                    },
                    label = { Text("कंडक्टर यूनिक आईडी (Conductor ID — जैसे CND-2041)") },
                    supportingText = {
                        val matched = staffByUniqueId[conductorStaffId.trim().uppercase()]
                        if (matched != null) {
                            Text("✓ लिंक किया गया: ${matched.displayName}", color = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("conductor_unique_id_input")
                )

                HorizontalDivider()

                // Bus In-Charge Teachers (2 Teachers per Route for Arrival & Departure)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "बस प्रभारी शिक्षक 1 एवं 2 (2 Teachers — आगमन व प्रस्थान)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "प्रत्येक बस रूट पर विद्यार्थियों के आगमन (सुबह) व प्रस्थान (दोपहर) की देखभाल व उपस्थिति दर्ज करने हेतु 2 बस प्रभारी शिक्षक नियुक्त करें।",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Teacher 1 (Arrival / In-Charge 1)
                Text(
                    text = "प्रभारी शिक्षक 1 (Teacher 1 — आगमन / Arrival)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
                if (teacherCandidates.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        teacherCandidates.take(10).forEach { staff ->
                            val uid = staff.userId.ifBlank { staff.id }
                            val uniq = staff.resolvedUniqueId
                            FilterChip(
                                selected = (inchargeUid == uid && uid.isNotBlank()) ||
                                    (inchargeStaffId.equals(uniq, ignoreCase = true) && uniq.isNotBlank()),
                                onClick = {
                                    inchargeUid = uid
                                    inchargeStaffId = uniq
                                    inchargeName = staff.displayName
                                    if (staff.mobileNumber.isNotBlank()) inchargeMobile = staff.mobileNumber
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.PersonPin, contentDescription = null)
                                },
                                label = { Text("${staff.displayName.take(14)} ($uniq)") },
                                modifier = Modifier.testTag("incharge_teacher_chip_$uid")
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inchargeName,
                        onValueChange = { inchargeName = it },
                        label = { Text("प्रभारी शिक्षक 1 नाम") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("incharge_teacher_name_input")
                    )
                    OutlinedTextField(
                        value = inchargeMobile,
                        onValueChange = { inchargeMobile = it },
                        label = { Text("मोबाइल नं. 1") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("incharge_teacher_mobile_input")
                    )
                }
                OutlinedTextField(
                    value = inchargeStaffId,
                    onValueChange = { typed ->
                        inchargeStaffId = typed.uppercase()
                        val matched = staffByUniqueId[typed.trim().uppercase()]
                        if (matched != null) {
                            inchargeUid = matched.userId.ifBlank { matched.id }
                            if (matched.displayName.isNotBlank()) inchargeName = matched.displayName
                            if (matched.mobileNumber.isNotBlank()) inchargeMobile = matched.mobileNumber
                        }
                    },
                    label = { Text("शिक्षक 1 यूनिक आईडी (Teacher ID — जैसे TCH-4821)") },
                    supportingText = {
                        val matched = staffByUniqueId[inchargeStaffId.trim().uppercase()]
                        if (matched != null) {
                            Text("✓ लिंक किया गया: ${matched.displayName}", color = MaterialTheme.colorScheme.primary)
                        } else {
                            Text("शिक्षक की Firebase ID की आवश्यकता नहीं — केवल यूनिक ID चुनें या लिखें")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("incharge_teacher_unique_id_input")
                )

                Spacer(Modifier.height(4.dp))

                // Teacher 2 (Departure / In-Charge 2)
                Text(
                    text = "प्रभारी शिक्षक 2 (Teacher 2 — प्रस्थान / Departure)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
                if (teacherCandidates.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        teacherCandidates.take(10).forEach { staff ->
                            val uid = staff.userId.ifBlank { staff.id }
                            val uniq = staff.resolvedUniqueId
                            FilterChip(
                                selected = (incharge2Uid == uid && uid.isNotBlank()) ||
                                    (incharge2StaffId.equals(uniq, ignoreCase = true) && uniq.isNotBlank()),
                                onClick = {
                                    incharge2Uid = uid
                                    incharge2StaffId = uniq
                                    incharge2Name = staff.displayName
                                    if (staff.mobileNumber.isNotBlank()) incharge2Mobile = staff.mobileNumber
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.PersonPin, contentDescription = null)
                                },
                                label = { Text("${staff.displayName.take(14)} ($uniq)") },
                                modifier = Modifier.testTag("incharge_teacher2_chip_$uid")
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = incharge2Name,
                        onValueChange = { incharge2Name = it },
                        label = { Text("प्रभारी शिक्षक 2 नाम") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("incharge_teacher2_name_input")
                    )
                    OutlinedTextField(
                        value = incharge2Mobile,
                        onValueChange = { incharge2Mobile = it },
                        label = { Text("मोबाइल नं. 2") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("incharge_teacher2_mobile_input")
                    )
                }
                OutlinedTextField(
                    value = incharge2StaffId,
                    onValueChange = { typed ->
                        incharge2StaffId = typed.uppercase()
                        val matched = staffByUniqueId[typed.trim().uppercase()]
                        if (matched != null) {
                            incharge2Uid = matched.userId.ifBlank { matched.id }
                            if (matched.displayName.isNotBlank()) incharge2Name = matched.displayName
                            if (matched.mobileNumber.isNotBlank()) incharge2Mobile = matched.mobileNumber
                        }
                    },
                    label = { Text("शिक्षक 2 यूनिक आईडी (Teacher ID — जैसे TCH-5910)") },
                    supportingText = {
                        val matched = staffByUniqueId[incharge2StaffId.trim().uppercase()]
                        if (matched != null) {
                            Text("✓ लिंक किया गया: ${matched.displayName}", color = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("incharge_teacher2_unique_id_input")
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "रूट सक्रिय स्थिति (Active Route)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (active) "सक्रिय — दैनिक बस उपस्थिति हेतु उपलब्ध" else "निष्क्रिय — अस्थायी रूप से बंद",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = active,
                        onCheckedChange = { active = it },
                        modifier = Modifier.testTag("bus_route_active_switch")
                    )
                }

                if (!validationError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val error = BusRouteFilterHelper.validateRouteInput(
                        routeNo = routeNo,
                        routeName = routeName,
                        busNumber = busNumber,
                        driverMobile = driverMobile,
                        conductorMobile = conductorMobile,
                        inchargeMobile = inchargeMobile,
                        incharge2Mobile = incharge2Mobile
                    )
                    if (error != null) {
                        validationError = error
                        return@Button
                    }
                    validationError = null
                    val resolvedDriverUid = staffByUniqueId[driverStaffId.trim().uppercase()]?.let { it.userId.ifBlank { it.id } } ?: driverUid.trim()
                    val resolvedConductorUid = staffByUniqueId[conductorStaffId.trim().uppercase()]?.let { it.userId.ifBlank { it.id } } ?: conductorUid.trim()
                    val resolvedIncharge1Uid = staffByUniqueId[inchargeStaffId.trim().uppercase()]?.let { it.userId.ifBlank { it.id } } ?: inchargeUid.trim()
                    val resolvedIncharge2Uid = staffByUniqueId[incharge2StaffId.trim().uppercase()]?.let { it.userId.ifBlank { it.id } } ?: incharge2Uid.trim()

                    val result = (initialRoute ?: BusRoute()).copy(
                        routeNo = routeNo.trim(),
                        routeName = routeName.trim(),
                        busNumber = busNumber.trim().uppercase(),
                        stops = stops.trim(),
                        driverName = driverName.trim(),
                        driverMobile = driverMobile.trim(),
                        driverUid = resolvedDriverUid,
                        driverStaffId = driverStaffId.trim().uppercase(),
                        conductorName = conductorName.trim(),
                        conductorMobile = conductorMobile.trim(),
                        conductorUid = resolvedConductorUid,
                        conductorStaffId = conductorStaffId.trim().uppercase(),
                        inchargeTeacherName = inchargeName.trim(),
                        inchargeTeacherMobile = inchargeMobile.trim(),
                        inchargeTeacherUid = resolvedIncharge1Uid,
                        inchargeTeacherStaffId = inchargeStaffId.trim().uppercase(),
                        inchargeTeacher2Name = incharge2Name.trim(),
                        inchargeTeacher2Mobile = incharge2Mobile.trim(),
                        inchargeTeacher2Uid = resolvedIncharge2Uid,
                        inchargeTeacher2StaffId = incharge2StaffId.trim().uppercase(),
                        active = active
                    )
                    onSave(result)
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("save_bus_route_dialog_button")
            ) {
                Text(if (initialRoute == null) "रूट सेव करें" else "अपडेट सेव करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("रद्द करें")
            }
        }
    )
}

@Composable
fun ClassOrSectionEditorDialog(
    title: String,
    fieldLabel: String,
    placeholder: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(fieldLabel) },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_item_value_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value.trim()) },
                enabled = value.trim().isNotBlank(),
                modifier = Modifier.testTag("master_item_save_button")
            ) {
                Text("सेव करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}

@Composable
fun ConfirmMasterDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent),
                modifier = Modifier.testTag("confirm_master_delete_button")
            ) {
                Text("हटाएँ (Delete)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("रद्द करें")
            }
        }
    )
}
