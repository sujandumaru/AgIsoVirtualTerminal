/*******************************************************************************
** @file       BluetoothLink.cpp
** @author     Sujan Dumaru
** @copyright  The Open-Agriculture Developers
*******************************************************************************/
#include "BluetoothLink.hpp"

#include <sys/socket.h>

constexpr const char *JAVA_CLASS = "org/openagriculture/agisovt/BluetoothLink";

String BluetoothLink::address;

std::string BluetoothLink::start()
{
	int ends[2] = { -1, -1 };
	if (0 != socketpair(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0, ends))
	{
		return "fd:-1";
	}

	auto *env = getEnv();
	LocalRef<jclass> link(env->FindClass(JAVA_CLASS));
	env->CallStaticVoidMethod(link.get(), env->GetStaticMethodID(link.get(), "start", "(Landroid/content/Context;I)V"), getAppContext().get(), ends[0]);
	return "fd:" + std::to_string(ends[1]);
}

StringArray BluetoothLink::paired_devices()
{
	auto *env = getEnv();
	LocalRef<jclass> link(env->FindClass(JAVA_CLASS));
	LocalRef<jobjectArray> devices(static_cast<jobjectArray>(env->CallStaticObjectMethod(link.get(), env->GetStaticMethodID(link.get(), "pairedDevices", "()[Ljava/lang/String;"))));

	StringArray result;
	for (jsize i = 0; i < env->GetArrayLength(devices.get()); i++)
	{
		LocalRef<jstring> device(static_cast<jstring>(env->GetObjectArrayElement(devices.get(), i)));
		result.add(juceString(device.get()));
	}
	return result;
}

void BluetoothLink::connect(const String &newAddress)
{
	address = newAddress;
	auto *env = getEnv();
	LocalRef<jclass> link(env->FindClass(JAVA_CLASS));
	env->CallStaticVoidMethod(link.get(), env->GetStaticMethodID(link.get(), "connect", "(Ljava/lang/String;)V"), javaString(newAddress).get());
}

String BluetoothLink::get_address()
{
	return address;
}
