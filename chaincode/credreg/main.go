package main

import (
	"log"

	"github.com/hyperledger/fabric-contract-api-go/contractapi"
)

func main() {
	cc, err := contractapi.NewChaincode(&CredentialRegistry{})
	if err != nil {
		log.Panicf("khong tao duoc chaincode credreg: %v", err)
	}
	cc.Info.Title = "EduChain CredentialRegistry"
	cc.Info.Version = "1.0.0"
	if err := cc.Start(); err != nil {
		log.Panicf("khong khoi dong duoc chaincode credreg: %v", err)
	}
}
